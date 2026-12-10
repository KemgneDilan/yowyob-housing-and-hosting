// Offres et hôtels : recherche, détail, création, modification.
import { randomUUID } from "node:crypto";
import { all, get, insert, run, tx, update } from "./db.js";
import { fail, int, list, need, num, text } from "./http.js";
import { editableHotels, managedHotels, managesOffer, isAdmin, log } from "./users.js";
import { BLOCKING, DEFAULT_CLEANING, HIDDEN_RADIUS, RULES, isPlatform } from "../shared/price-units.js";
import { isDate, nightsBetween, occupation, overlaps, toTime } from "../shared/pricing.js";
import { checkFiles } from "./files.js";

const P = JSON.parse;

// ── Position protégée ───────────────────────────────────────
/** Nombre pseudo-aléatoire stable (0-1) tiré de l'identifiant : le cercle ne bouge pas d'une visite à l'autre. */
const seeded = (s, k) => { let h = 2166136261 ^ k; for (const c of s) h = Math.imul(h ^ c.charCodeAt(0), 16777619); return ((h >>> 0) % 10_000) / 10_000; };
/** Centre d'un cercle de HIDDEN_RADIUS mètres qui contient le logement, sans être centré dessus. */
export function blur(id, lat, lng) {
  if (lat == null || lng == null) return { lat: null, lng: null };
  const angle = seeded(id, 1) * 2 * Math.PI, dist = HIDDEN_RADIUS * (0.25 + 0.5 * seeded(id, 2));
  const dLat = (dist * Math.cos(angle)) / 111_320, dLng = (dist * Math.sin(angle)) / (111_320 * Math.cos((lat * Math.PI) / 180));
  return { lat: Math.round((lat + dLat) * 1e5) / 1e5, lng: Math.round((lng + dLng) * 1e5) / 1e5 };
}

/**
 * Offre telle qu'envoyée au site.
 * - price : jamais envoyé pour les services qui ne l'affichent pas (sauf au gérant de l'annonce).
 * - position : approximative pour les logements de particuliers, sauf `exact` (hôte, admin, séjour confirmé).
 */
export function toOffer(r, { showPrice, exact } = {}) {
  const { owner_id, hotel_id, parent_id, images, amenities, features, extras, featured, valid_from, valid_to, price, created_at, check_in, check_out, cleaning, ...o } = r;
  const hidden = RULES[r.platform].hiddenLocation && !exact;
  return {
    ...o, ownerId: owner_id, hotelId: hotel_id, parentId: parent_id, images: P(images), amenities: P(amenities), features: P(features), extras: P(extras),
    featured: !!featured, validFrom: valid_from, validTo: valid_to, createdAt: created_at,
    checkIn: check_in ?? "14:00", checkOut: check_out ?? "12:00", cleaning: cleaning ?? DEFAULT_CLEANING,
    price: RULES[r.platform].publicPrices || (showPrice && RULES[r.platform].paid) ? price : null,
    ...(hidden && { ...blur(r.id, r.lat, r.lng), address: "", approx: true, radius: HIDDEN_RADIUS }),
  };
}
export const toHotel = (h) => h && ({
  id: h.id, name: h.name, description: h.description, country: h.country, city: h.city, address: h.address, lat: h.lat, lng: h.lng, email: h.email, phone: h.phone,
  images: P(h.images), amenities: P(h.amenities), rating: h.rating, reviews: h.reviews, receptionOpen: h.reception_open, receptionClose: h.reception_close,
  cancellationPolicy: h.cancellation_policy, privatizationPrice: h.privatization_price, active: !!h.active,
  checkIn: h.check_in ?? "14:00", checkOut: h.check_out ?? "12:00", cleaning: h.cleaning ?? DEFAULT_CLEANING,
});
export const offerRow = async (id) => (await get("SELECT * FROM offers WHERE id = ? AND status <> 'deleted'", id));
export const hotelRow = async (id) => (await get("SELECT * FROM hotels WHERE id = ?", id));

// ── Disponibilités (nettoyage compris) ──────────────────────
const IN = BLOCKING.map(() => "?").join(",");
/** Séjours qui touchent la période (un jour de marge de chaque côté pour les heures et le nettoyage). */
export const stays = async (from, to) => (await all(
  `SELECT u.offer_id, b.id, b.start_date AS start, b.end_date AS end, COALESCE(b.check_in, '14:00') AS checkIn, COALESCE(b.check_out, '12:00') AS checkOut, b.cleaning
   FROM booking_units u JOIN bookings b ON b.id = u.booking_id WHERE b.status IN (${IN}) AND b.start_date <= ? AND b.end_date >= ?`,
  ...BLOCKING, to, from,
));
/** Horaires d'un logement (ou d'un hôtel) pour une nouvelle réservation. */
export const timesOf = (o) => ({ checkIn: o.check_in ?? "14:00", checkOut: o.check_out ?? "12:00", cleaning: o.cleaning ?? DEFAULT_CLEANING });
/** Logements déjà pris, parmi `units`, entre deux dates. */
export async function busyIds(from, to, units, exceptBooking = 0) {
  const list = (await stays(from, to)).filter((s) => s.id !== exceptBooking);
  return new Set(units.filter((u) => list.some((s) => s.offer_id === u.id && overlaps(s, { start: from, end: to, ...timesOf(u) }))).map((u) => u.id));
}
export const isFree = async (unit, from, to, exceptBooking = 0) => !(await busyIds(from, to, [unit], exceptBooking)).size;
/** Offre ouverte à la réservation (et dont l'hôtel est actif). */
export const isOpen = async (o) => o.status === "active" && (!o.hotel_id || !!(await hotelRow(o.hotel_id))?.active);

/** Calendrier : séjours à venir, et heure à laquelle le logement redevient libre (départ + nettoyage). */
async function calendar(units) {
  if (!units.length) return [];
  const ids = JSON.stringify(units.map((u) => u.id));
  const rows = await all(
    `SELECT DISTINCT b.id, u.offer_id, b.start_date AS start, b.end_date AS end, COALESCE(b.check_in, '14:00') AS checkIn, COALESCE(b.check_out, '12:00') AS checkOut, b.cleaning
     FROM booking_units u JOIN bookings b ON b.id = u.booking_id WHERE u.offer_id IN (SELECT value FROM json_each(?)) AND b.status IN (${IN}) AND b.end_date >= date('now') ORDER BY b.start_date`,
    ids, ...BLOCKING,
  );
  return rows.map((s) => {
    const free = occupation(s)[1] - Date.parse(`${s.end}T00:00:00Z`) / 60_000;
    return { from: s.start, to: s.end, unit: s.offer_id, arrival: s.checkIn, freeAt: toTime(free), freeDay: free >= 1440 ? 1 : 0, partial: units.length > 1 };
  });
}

// ── Recherche tolérante aux fautes ──────────────────────────
const norm = (s) => String(s ?? "").toLowerCase().normalize("NFD").replace(/[̀-ͯ]/g, "");
function distance(a, b) {
  let prev = Array.from({ length: b.length + 1 }, (_, i) => i);
  for (let i = 1; i <= a.length; i++) {
    const cur = [i];
    for (let j = 1; j <= b.length; j++) cur[j] = Math.min(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + (a[i - 1] === b[j - 1] ? 0 : 1));
    prev = cur;
  }
  return prev[b.length];
}
export function matches(o, q) {
  const hay = norm([o.title, o.host, o.city, o.district, o.address, o.category, o.description, o.amenities, o.extras].join(" "));
  const words = hay.split(/[^a-z0-9]+/);
  return norm(q).slice(0, 80).split(/\s+/).filter(Boolean).every((w) => hay.includes(w) || (w.length > 3 && words.some((x) => Math.abs(x.length - w.length) <= 1 && distance(x, w) <= 1)));
}
/** Affinité (0-100) entre les centres d'intérêt de deux personnes. */
export function affinity(a, b) {
  const A = new Set(a.map(norm)), B = new Set(b.map(norm));
  if (!A.size || !B.size) return 0;
  const common = [...A].filter((x) => B.has(x)).length;
  return Math.round((100 * common) / new Set([...A, ...B]).size);
}

const csv = (v) => (text(v) ? v.split(",").map((x) => x.trim()).filter(Boolean) : []);

export async function searchOffers(query, user) {
  const platform = query.platform;
  need(isPlatform(platform), "Paramètre platform invalide");
  const rules = RULES[platform];
  const visible = (await all("SELECT * FROM offers WHERE platform = ? AND status = 'active' AND parent_id IS NULL AND (hotel_id IS NULL OR hotel_id IN (SELECT id FROM hotels WHERE active = 1))", platform));
  const today = new Date().toISOString().slice(0, 10);
  let rows = visible.filter((o) => !o.valid_to || o.valid_to >= today);
  const facets = {
    cities: [...new Set(rows.map((o) => o.city))].sort(), categories: [...new Set(rows.map((o) => o.category))].sort(),
    countries: [...new Set(rows.map((o) => o.country))].sort(), maxPrice: rules.publicPrices ? Math.max(0, ...rows.map((o) => o.price)) : null,
  };
  const total = rows.length;
  const { q, city, category, country, hotelId } = query;
  if (text(q)) rows = rows.filter((o) => matches(o, q));
  if (text(city)) rows = rows.filter((o) => o.city === city);
  if (text(category)) rows = rows.filter((o) => o.category === category);
  if (text(country)) rows = rows.filter((o) => o.country === country);
  if (text(hotelId)) rows = rows.filter((o) => o.hotel_id === hotelId);
  if (query.featured === "true") rows = rows.filter((o) => o.featured);
  const guests = num(query.guests), maxPrice = num(query.maxPrice), minRating = num(query.minRating);
  if (guests) rows = rows.filter((o) => o.capacity >= guests);
  if (minRating) rows = rows.filter((o) => o.rating >= minRating);
  if (maxPrice && rules.publicPrices) rows = rows.filter((o) => o.price <= maxPrice);
  const am = csv(query.amenities), fe = csv(query.features);
  if (nightsBetween(query.from, query.to) > 0) {
    const rooms = (await all("SELECT * FROM offers WHERE parent_id IS NOT NULL AND status = 'active'"));
    const unitsOf = (o) => (o.kind === "house" ? rooms.filter((r) => r.parent_id === o.id) : [o]);
    const taken = await busyIds(query.from, query.to, rows.flatMap(unitsOf));
    rows = rows.filter((o) => unitsOf(o).some((u) => !taken.has(u.id)));
  }
  // Tendance : séjours réservés ces 60 derniers jours, puis nombre d'avis.
  const recent = query.sort === "tendance" ? new Map((await all("SELECT offer_id AS id, COUNT(*) AS n FROM bookings WHERE created_at >= datetime('now', '-60 days') AND offer_id IS NOT NULL GROUP BY offer_id")).map((x) => [x.id, x.n])) : null;

  const tastes = platform === "room-renting" && user?.interests.length ? new Map((await all("SELECT id, interests FROM users WHERE is_host = 1")).map((h) => [h.id, P(h.interests)])) : null;
  let items = rows.map((r) => {
    const o = toOffer(r);
    if (tastes) o.affinity = affinity(user.interests, tastes.get(r.owner_id) ?? []);
    // Pertinence : part des souhaits satisfaits, puis affinité et note.
    const wishes = [...am.map((a) => norm(r.amenities).includes(norm(a))), ...fe.map((f) => o.features.includes(f))];
    o.score = (wishes.length ? (100 * wishes.filter(Boolean).length) / wishes.length : 0) + (o.affinity ?? 0) + (o.featured ? 10 : 0) + o.rating * 4;
    o.allWishes = wishes.every(Boolean);
    o.trend = recent ? (recent.get(r.id) ?? 0) * 10 + r.reviews : 0;
    // Distance calculée sur la vraie position, mais arrondie au kilomètre quand l'adresse est protégée.
    if (num(query.lat) !== undefined && num(query.lng) !== undefined && r.lat != null) {
      const d = km(Number(query.lat), Number(query.lng), r.lat, r.lng);
      o.distance = o.approx ? Math.max(1, Math.round(d)) : d;
    }
    return o;
  });
  // House Renting traite les services comme des préférences ; ailleurs ce sont des filtres.
  if (platform !== "house-renting") items = items.filter((o) => o.allWishes);
  const sorts = {
    note: (a, b) => b.rating - a.rating || b.reviews - a.reviews,
    populaire: (a, b) => b.reviews - a.reviews,
    tendance: (a, b) => b.trend - a.trend || b.rating - a.rating,
    recent: (a, b) => (b.createdAt > a.createdAt ? 1 : b.createdAt < a.createdAt ? -1 : 0),
    proche: (a, b) => (a.distance ?? 1e9) - (b.distance ?? 1e9),
    ...(rules.publicPrices && { "prix-asc": (a, b) => a.price - b.price, "prix-desc": (a, b) => b.price - a.price }),
  };
  items.sort(sorts[Object.hasOwn(sorts, query.sort ?? "") ? query.sort : ""] ?? ((a, b) => b.score - a.score));
  const found = items.length, limit = Math.min(Math.max(num(query.limit) ?? 9, 1), 100), page = Math.max(Math.floor(num(query.page) ?? 1), 1);
  items = items.slice((page - 1) * limit, page * limit).map(({ score, allWishes, trend, ...o }) => o);
  return { items, found, page, pages: Math.max(1, Math.ceil(found / limit)), total, facets };
}
function km(a, b, c, d) {
  const r = Math.PI / 180, x = Math.sin(((c - a) * r) / 2) ** 2 + Math.cos(a * r) * Math.cos(c * r) * Math.sin(((d - b) * r) / 2) ** 2;
  return Math.round(12742 * Math.asin(Math.sqrt(x)) * 10) / 10;
}

export const childRooms = async (id) => (await all("SELECT * FROM offers WHERE parent_id = ? AND status = 'active'", id));

export const toReview = (r) => ({ id: r.id, bookingId: r.booking_id, rating: r.rating, comment: r.comment, reply: r.reply, createdAt: r.created_at, author: `${r.first_name} ${r.last_name[0]}.`, avatar: r.avatar ?? null, offerId: r.offer_id, hotelId: r.hotel_id, offerTitle: r.o_title, hotelName: r.h_name });
export const reviewsWhere = async (where, ...p) => (await all(`SELECT r.*, u.first_name, u.last_name, u.avatar, o.title AS o_title, h.name AS h_name FROM reviews r JOIN users u ON u.id = r.user_id LEFT JOIN offers o ON o.id = r.offer_id LEFT JOIN hotels h ON h.id = r.hotel_id WHERE ${where} ORDER BY r.id DESC`, ...p)).map(toReview);

/** Le voyageur a un séjour confirmé ici : il peut voir l'adresse exacte. */
const confirmedGuest = async (user, ids) => !!user && !!(await get(
  `SELECT 1 FROM bookings b JOIN booking_units u ON u.booking_id = b.id WHERE b.user_id = ? AND b.status IN ('CONFIRMED','COMPLETED') AND (u.offer_id IN (SELECT value FROM json_each(?)) OR b.offer_id IN (SELECT value FROM json_each(?))) LIMIT 1`,
  user.id, JSON.stringify(ids), JSON.stringify(ids),
));

export async function offerDetail(id, user, query) {
  const r = (await offerRow(id));
  const staff = user && r && (r.hotel_id ? (await managedHotels(user)).includes(r.hotel_id) : r.owner_id === user.id);
  const mine = staff || (user && isAdmin(user));
  if (!r || (r.status !== "active" && !mine && !r.hotel_id) || (r.status === "disabled" && !mine)) fail(404, "Offre introuvable");
  const hotel = r.hotel_id ? toHotel((await hotelRow(r.hotel_id))) : null;
  if (hotel && !hotel.active && !mine) fail(404, "Offre introuvable");
  const parent = r.parent_id ? (await offerRow(r.parent_id)) : null;
  const rooms = r.kind === "house" ? await childRooms(r.id) : [];
  const exact = !!mine || (await confirmedGuest(user, [r.id, r.parent_id, ...rooms.map((x) => x.id)].filter(Boolean)));
  const dates = nightsBetween(query.from, query.to) > 0;
  const others = hotel ? await all("SELECT * FROM offers WHERE hotel_id = ? AND id <> ? AND status = 'active'", r.hotel_id, id) : [];
  const taken = dates ? await busyIds(query.from, query.to, [r, ...rooms, ...others]) : new Set();
  const withFree = (x) => ({ ...toOffer(x, { showPrice: mine, exact }), free: x.status === "active" && !taken.has(x.id) });
  const hostRow = r.owner_id ? (await get("SELECT id, first_name, bio, interests, city, kyc_status, avatar, created_at FROM users WHERE id = ?", r.owner_id)) : null;
  const unitsForCalendar = r.kind === "house" ? rooms : [r];
  const house = r.kind === "house" ? { ...r, free: rooms.length > 0 && rooms.some((x) => !taken.has(x.id)) } : null;
  return {
    offer: { ...withFree(r), ...(house && { free: house.free }), mine: !!mine, canEdit: !!user && (await managesOffer(user, r)), exact },
    hotel,
    rooms: rooms.map(withFree),
    others: others.map(withFree),
    parent: parent ? { id: parent.id, title: parent.title } : null,
    host: hostRow ? { id: hostRow.id, name: hostRow.first_name, bio: hostRow.bio, interests: P(hostRow.interests), city: hostRow.city, verified: hostRow.kyc_status === "APPROVED", avatar: hostRow.avatar, since: hostRow.created_at } : null,
    reviews: hotel ? (await reviewsWhere("r.hotel_id = ?", r.hotel_id)) : (await reviewsWhere("r.offer_id = ? OR r.offer_id IN (SELECT id FROM offers WHERE parent_id = ?)", id, id)),
    busy: await calendar(unitsForCalendar),
  };
}

/** Hôtes d'un service, pour les présenter (Room Renting). */
export async function listHosts(platform) {
  need(isPlatform(platform) && platform !== "hotelhub", "Paramètre platform invalide");
  const rows = await all(
    `SELECT u.id, u.first_name, u.city, u.bio, u.interests, u.avatar, COUNT(o.id) AS offers, ROUND(AVG(o.rating), 2) AS rating, SUM(o.reviews) AS reviews, MIN(o.id) AS offer
     FROM users u JOIN offers o ON o.owner_id = u.id AND o.platform = ? AND o.status = 'active' AND o.parent_id IS NULL
     WHERE u.deleted = 0 AND u.suspended = 0 GROUP BY u.id ORDER BY reviews DESC LIMIT 12`, platform,
  );
  return rows.map((h) => ({ id: h.id, name: h.first_name, city: h.city, bio: h.bio, interests: P(h.interests), avatar: h.avatar, offers: h.offers, rating: h.rating, reviews: h.reviews, offer: h.offer }));
}

// ── Hôtels ──────────────────────────────────────────────────
export async function listHotels(query) {
  let rows = (await all("SELECT * FROM hotels WHERE active = 1 ORDER BY rating DESC"));
  if (text(query.city)) rows = rows.filter((h) => h.city === query.city);
  if (text(query.q)) rows = rows.filter((h) => matches({ title: h.name, city: h.city, address: h.address, description: h.description, amenities: h.amenities }, query.q));
  const prices = (await all("SELECT hotel_id, price FROM offers WHERE hotel_id IS NOT NULL AND status = 'active'"));
  return rows.map((h) => {
    const rooms = prices.filter((r) => r.hotel_id === h.id);
    return { ...toHotel(h), rooms: rooms.length, fromPrice: rooms.length ? Math.min(...rooms.map((r) => r.price)) : null };
  });
}
export async function hotelDetail(id, query, user) {
  const h = (await hotelRow(id));
  if (!h || (!h.active && !(user && (await managedHotels(user)).includes(id)))) fail(404, "Hôtel introuvable");
  const dates = nightsBetween(query.from, query.to) > 0;
  const rooms = (await all("SELECT * FROM offers WHERE hotel_id = ? AND status IN ('active','inactive') ORDER BY number", id));
  const taken = dates ? await busyIds(query.from, query.to, rooms) : new Set();
  const manager = (await get("SELECT id, first_name, last_name FROM users WHERE role='DIRECTEUR' AND hotel_id = ? AND deleted = 0 AND suspended = 0", id)) ?? (await get("SELECT id, first_name, last_name FROM users WHERE id = ?", h.owner_id));
  return {
    hotel: toHotel(h),
    rooms: rooms.map((r) => ({ ...toOffer(r), free: r.status === "active" && !taken.has(r.id) })),
    canPrivatize: !!h.privatization_price && dates && rooms.length > 0 && rooms.every((r) => !taken.has(r.id)),
    manager: manager ? { id: manager.id, name: `${manager.first_name} ${manager.last_name}` } : null,
    reviews: (await reviewsWhere("r.hotel_id = ?", id)),
  };
}
const TIME = /^([01]\d|2[0-3]):[0-5]\d$/;
/** Heures d'arrivée et de départ, et temps de nettoyage (15 min à 12 h). */
function times(b, row) {
  for (const [k, c] of [["checkIn", "check_in"], ["checkOut", "check_out"]]) if (b[k] !== undefined) { need(TIME.test(b[k]), "Heure invalide"); row[c] = b[k]; }
  if (b.cleaning !== undefined) row.cleaning = int(b.cleaning, 0, 720, "Temps de nettoyage invalide (0 à 720 minutes)");
}
export async function updateHotel(user, id, b) {
  if (!(await editableHotels(user)).includes(id)) fail(403, "Accès réservé");
  const row = {};
  for (const [k, c] of [["name", "name"], ["description", "description"], ["country", "country"], ["city", "city"], ["address", "address"], ["email", "email"], ["phone", "phone"], ["cancellationPolicy", "cancellation_policy"]])
    if (b[k] !== undefined) row[c] = text(b[k]) ?? "";
  need(row.name !== "" && row.city !== "", "Nom et ville obligatoires");
  for (const [k, c] of [["receptionOpen", "reception_open"], ["receptionClose", "reception_close"]])
    if (b[k] !== undefined) { need(TIME.test(b[k]), "Heure invalide"); row[c] = b[k]; }
  times(b, row);
  for (const k of ["lat", "lng"]) if (b[k] !== undefined) row[k] = num(b[k]) ?? null;
  if (b.privatizationPrice !== undefined) row.privatization_price = num(b.privatizationPrice) ? int(b.privatizationPrice, 1, 1e9, "Prix invalide") : null;
  if (b.images !== undefined) row.images = JSON.stringify((await images(b.images, user, 1)));
  if (b.amenities !== undefined) row.amenities = JSON.stringify(list(b.amenities));
  if (b.active !== undefined) row.active = b.active ? 1 : 0;
  (await update("hotels", id, row));
  // Les chambres suivent leur hôtel : nom, adresse, position, horaires.
  const h = (await hotelRow(id));
  (await run("UPDATE offers SET host = ?, city = ?, country = ?, district = ?, lat = ?, lng = ?, check_in = ?, check_out = ?, cleaning = ? WHERE hotel_id = ?", h.name, h.city, h.country, h.address, h.lat, h.lng, h.check_in, h.check_out, h.cleaning, id));
  await log(user, "Hôtel modifié", h.name);
  return toHotel(h);
}

// ── Création et modification d'offres ───────────────────────
async function images(v, user, min) {
  const l = list(v, 8);
  need(l.length >= min, min > 1 ? "Ajoutez exactement 5 photos" : "Ajoutez au moins une photo");
  need(l.every((u) => /^https:\/\//.test(u) || /^\/api\/files\//.test(u)), "Photo invalide");
  (await checkFiles(l, user));
  return l;
}
/** Room Renting : participation aux charges (0 = accueil gratuit). Ailleurs : prix par nuit. */
const priceOf = (platform, v) => (platform === "room-renting" ? int(v ?? 0, 0, 100_000_000, "Participation aux charges invalide") : int(v, 1, 100_000_000, "Prix par nuit invalide"));
async function offerFields(b, platform, user, creating) {
  const row = {};
  const has = (k) => b[k] !== undefined;
  if (creating || has("title")) { row.title = text(b.title, 160); need(row.title, "Titre obligatoire"); }
  if (creating || has("category")) { row.category = text(b.category, 60); need(row.category, "Type obligatoire"); }
  if (platform !== "hotelhub") {
    if (creating || has("city")) { row.city = text(b.city, 80); need(row.city, "Ville obligatoire"); }
    for (const k of ["country", "district", "address"]) if (has(k)) row[k] = text(b[k], 200) ?? (k === "country" ? "Cameroun" : "");
    for (const k of ["lat", "lng"]) if (has(k)) row[k] = num(b[k]) ?? null;
    for (const [k, c] of [["validFrom", "valid_from"], ["validTo", "valid_to"]]) if (has(k)) { need(!b[k] || isDate(b[k]), "Date invalide"); row[c] = b[k] || null; }
    need(!row.valid_from === !row.valid_to, "Renseignez les deux dates de validité, ou aucune");
    need(!row.valid_from || row.valid_from <= row.valid_to, "La date de fin doit suivre la date de début");
    times(b, row);
  } else if (creating || has("number")) { row.number = text(String(b.number ?? ""), 10); need(row.number, "Numéro de chambre obligatoire"); }
  if (has("description")) row.description = text(b.description) ?? "";
  if (has("rules")) row.rules = text(b.rules) ?? "";
  if (RULES[platform].paid && (creating || has("price")) && !(platform === "room-renting" && b.kind === "house" && creating)) row.price = priceOf(platform, b.price);
  if (creating || has("capacity")) row.capacity = int(b.capacity, 1, 50, "Capacité invalide");
  for (const k of ["bedrooms", "surface"]) if (has(k)) row[k] = b[k] ? int(b[k], 1, 100_000, "Nombre invalide") : null;
  if (creating || has("images")) row.images = JSON.stringify((await images(b.images, user, platform === "room-renting" && creating ? 5 : 1)));
  if (has("video")) { row.video = text(b.video) ?? null; if (row.video) { need(/^\/api\/files\//.test(row.video), "Vidéo invalide"); (await checkFiles([row.video], user)); } }
  for (const k of ["amenities", "features"]) if (has(k)) row[k] = JSON.stringify(list(b[k]));
  if (has("extras")) row.extras = JSON.stringify((Array.isArray(b.extras) ? b.extras : []).map((x) => ({ title: text(x?.title, 120), description: text(x?.description, 500) ?? "", category: text(x?.category, 40) ?? "Partage" })).filter((x) => x.title).slice(0, 10));
  return row;
}
export async function createOffer(user, b) {
  const platform = b.platform;
  need(isPlatform(platform), "Service inconnu");
  const row = (await offerFields(b, platform, user, true));
  const id = `${{ hotelhub: "hh", "house-renting": "hr", "room-renting": "rr" }[platform]}-${randomUUID().slice(0, 8)}`;
  const common = { ...row, id, platform, host: user.firstName };
  if (platform === "hotelhub") {
    const hotelId = text(b.hotelId) ?? user.hotelId;
    if (!(await editableHotels(user)).includes(hotelId)) fail(403, "Accès réservé");
    const h = (await hotelRow(hotelId));
    need(!(await get("SELECT 1 FROM offers WHERE hotel_id = ? AND number = ? AND status <> 'deleted'", hotelId, row.number)), "Ce numéro de chambre existe déjà");
    Object.assign(common, { hotel_id: hotelId, kind: "room", host: h.name, city: h.city, country: h.country, district: h.address, lat: h.lat, lng: h.lng, rating: h.rating, reviews: h.reviews, check_in: h.check_in, check_out: h.check_out, cleaning: h.cleaning });
  } else {
    if (!user.isHost) fail(403, "Faites d'abord vérifier votre identité pour devenir hôte");
    common.owner_id = user.id;
  }
  if (platform !== "room-renting" || b.kind !== "house") {
    (await insert("offers", common));
    await log(user, "Annonce publiée", row.title, platform);
    return toOffer((await offerRow(id)), { showPrice: true, exact: true });
  }
  // Maison d'hôtes : au moins une chambre, et la surface totale couvre les chambres.
  const rooms = (Array.isArray(b.rooms) ? b.rooms : []).slice(0, 20);
  need(rooms.length >= 1, "Une maison doit contenir au moins une chambre");
  need(row.surface, "Indiquez la surface totale de la maison");
  const parsed = rooms.map((r) => ({ title: text(r.title, 120) ?? fail(400, "Titre de chambre obligatoire"), surface: int(r.surface, 1, 10_000, "Surface de chambre invalide"), capacity: int(r.capacity ?? 2, 1, 20, "Capacité invalide"), price: priceOf(platform, r.price) }));
  need(parsed.reduce((s, r) => s + r.surface, 0) <= row.surface, "La surface totale doit couvrir celle des chambres");
  (await tx(async () => {
    (await insert("offers", { ...common, kind: "house", price: 0, bedrooms: parsed.length, capacity: parsed.reduce((s, r) => s + r.capacity, 0) }));
    for (const [i, r] of parsed.entries()) (await insert("offers", { ...common, ...r, id: `${id}-${i + 1}`, kind: "room", parent_id: id, category: "Chambre d'Hôte", extras: "[]", bedrooms: null }));
  }));
  await log(user, "Annonce publiée", row.title, platform);
  return toOffer((await offerRow(id)), { showPrice: true, exact: true });
}
export async function editOffer(user, id, b) {
  const o = (await offerRow(id)) ?? fail(404, "Offre introuvable");
  if (!(await managesOffer(user, o))) fail(403, "Accès réservé");
  const row = (await offerFields({ ...b, kind: o.kind }, o.platform, user, false));
  if (o.kind === "house") delete row.price;
  if (b.status !== undefined) {
    need(["active", "inactive"].includes(b.status), "Statut invalide");
    if (o.status === "disabled") fail(403, "Cette annonce a été désactivée par un administrateur");
    row.status = b.status;
  }
  if (row.number) need(!(await get("SELECT 1 FROM offers WHERE hotel_id = ? AND number = ? AND id <> ? AND status <> 'deleted'", o.hotel_id, row.number, id)), "Ce numéro de chambre existe déjà");
  (await update("offers", id, row));
  // Les chambres d'une maison d'hôtes suivent ses horaires et son adresse.
  if (o.kind === "house") {
    const shared = Object.fromEntries(Object.entries(row).filter(([k]) => ["check_in", "check_out", "cleaning", "city", "district", "address", "lat", "lng", "country"].includes(k)));
    for (const r of await all("SELECT id FROM offers WHERE parent_id = ?", id)) await update("offers", r.id, shared);
  }
  await log(user, b.status !== undefined && Object.keys(row).length === 1 ? (b.status === "active" ? "Annonce rendue disponible" : "Annonce rendue indisponible") : "Annonce modifiée", o.title);
  return toOffer((await offerRow(id)), { showPrice: true, exact: true });
}
export const hasActiveBooking = async (id) => !!(await get(`SELECT 1 FROM booking_units u JOIN bookings b ON b.id = u.booking_id WHERE (u.offer_id = ? OR u.offer_id IN (SELECT id FROM offers WHERE parent_id = ?)) AND b.status IN (${IN}) LIMIT 1`, id, id, ...BLOCKING));
export async function removeOffer(user, id) {
  const o = (await offerRow(id)) ?? fail(404, "Offre introuvable");
  if (!(await managesOffer(user, o))) fail(403, "Accès réservé");
  if ((await hasActiveBooking(id))) fail(409, "Des réservations sont en cours : annulez-les d'abord");
  (await run("UPDATE offers SET status = 'deleted' WHERE id = ? OR parent_id = ?", id, id));
  await log(user, "Annonce supprimée", o.title);
}
/** Annonces gérées : toutes celles des hôtels suivis (même par un réceptionniste), ou celles de l'hôte. */
export const managedOffers = async (user) => {
  const hotels = (await managedHotels(user));
  const rows = hotels.length ? (await all(`SELECT * FROM offers WHERE status <> 'deleted' AND hotel_id IN (${hotels.map(() => "?").join(",")}) ORDER BY number`, ...hotels)) : (await all("SELECT * FROM offers WHERE status <> 'deleted' AND owner_id = ? ORDER BY created_at DESC, id", user.id));
  return rows.map((r) => ({ ...toOffer(r, { showPrice: true, exact: true }) }));
};
