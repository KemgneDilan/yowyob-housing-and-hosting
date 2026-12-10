import { all, get, insert } from "./db.js";
import { fail } from "./http.js";

export const publicUser = (r) => r && ({
  id: r.id, firstName: r.first_name, lastName: r.last_name, email: r.email, role: r.role, isHost: !!r.is_host, kycStatus: r.kyc_status, idStatus: r.id_status ?? "NONE",
  avatar: r.avatar ?? null, hotelId: r.hotel_id, phone: r.phone ?? "", city: r.city ?? "", address: r.address ?? "", gender: r.gender ?? "", birthDate: r.birth_date ?? "", bio: r.bio ?? "",
  interests: JSON.parse(r.interests), suspended: !!r.suspended, createdAt: r.created_at,
});
/** Utilisateur utilisable : ni suspendu, ni supprimé. */
export const findUserById = async (id) => publicUser((await get("SELECT * FROM users WHERE id = ? AND suspended = 0 AND deleted = 0", id))) ?? null;
export const fullName = (u) => `${u.firstName ?? u.first_name} ${u.lastName ?? u.last_name}`;

/** Un seul rôle d'administration, avec tous les droits (finances comprises). */
export const isAdmin = (u) => u.role === "ADMIN";
export const requireRole = (u, ...roles) => roles.includes(u.role) || fail(403, "Accès réservé");
export const requireAdmin = (u) => isAdmin(u) || fail(403, "Accès réservé");

/** Hôtels dont cette personne voit les réservations (PDG, gérant, réceptionniste). */
export const managedHotels = async (u) =>
  u.role === "PDG" ? (await all("SELECT id FROM hotels WHERE owner_id = ?", u.id)).map((h) => h.id) : ["DIRECTEUR", "RECEPTIONNISTE"].includes(u.role) && u.hotelId ? [u.hotelId] : [];
/** Hôtels que cette personne peut modifier : chambres, réglages, équipe. Le réceptionniste ne gère que les réservations. */
export const editableHotels = async (u) => (u.role === "RECEPTIONNISTE" ? [] : managedHotels(u));
/** Peut modifier l'annonce (et non seulement traiter ses réservations). */
export const managesOffer = async (u, o) => (o.hotel_id ? (await editableHotels(u)).includes(o.hotel_id) : o.owner_id === u.id);
/** Personnes à prévenir pour une offre ou un hôtel : gérants et réceptionnistes, sinon le propriétaire. */
export async function managersOf({ owner_id, hotel_id }) {
  if (!hotel_id) return owner_id ? [owner_id] : [];
  const staff = (await all("SELECT id FROM users WHERE role IN ('DIRECTEUR','RECEPTIONNISTE') AND hotel_id = ? AND deleted = 0", hotel_id)).map((d) => d.id);
  return staff.length ? staff : [(await get("SELECT owner_id FROM hotels WHERE id = ?", hotel_id))?.owner_id].filter(Boolean);
}
export const notify = async (userId, text, params = {}, link = null) => (await insert("notifications", { user_id: userId, text, params: JSON.stringify(params), link }));
export const notifyAdmins = async (text, params, link) => { for (const a of await all("SELECT id FROM users WHERE role = 'ADMIN' AND deleted = 0")) await notify(a.id, text, params, link); };
export const setting = async (k) => JSON.parse((await get("SELECT value FROM settings WHERE key = ?", k)).value);
export const balance = async (id) => (await get("SELECT COALESCE(SUM(amount),0) AS s FROM wallet_tx WHERE user_id = ?", id)).s;
export const walletTx = async (user_id, amount, type, booking_id = null) => amount && (await insert("wallet_tx", { user_id, amount, type, booking_id }));
/** Journal de la plateforme : toute action, de n'importe quel compte, y est notée. */
export const log = async (who, action, target, details = "") => (await insert("admin_log", { admin_id: who.id, action, target: String(target ?? ""), details: String(details ?? "") }));
export const adminLog = log;
