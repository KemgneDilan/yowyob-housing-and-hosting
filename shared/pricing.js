// Calcul des nuits et du total : la même règle pour le site et l'API.

/** Vraie date au format AAAA-MM-JJ (le 31 février est refusé). */
export function isDate(d) {
  if (typeof d !== "string" || !/^\d{4}-\d{2}-\d{2}$/.test(d)) return false;
  const t = new Date(`${d}T12:00:00Z`);
  return !Number.isNaN(t.getTime()) && t.toISOString().slice(0, 10) === d;
}
export function nightsBetween(start, end) {
  if (!isDate(start) || !isDate(end)) return 0;
  return Math.round((Date.parse(`${end}T12:00:00Z`) - Date.parse(`${start}T12:00:00Z`)) / 86_400_000);
}
export function quote(price, start, end) {
  const nights = nightsBetween(start, end);
  return nights > 0 ? { nights, total: nights * price } : null;
}
/** Acompte de 50 %. */
export const deposit = (total) => Math.round(total * 0.5);

/** "14:30" → 870 minutes. */
export const toMinutes = (t) => { const [h, m] = String(t ?? "00:00").split(":").map(Number); return (h || 0) * 60 + (m || 0); };
/** 870 → "14:30" ; au-delà de minuit, on repart de 00:00. */
export const toTime = (m) => `${String(Math.floor((m % 1440) / 60)).padStart(2, "0")}:${String(m % 60).padStart(2, "0")}`;
/**
 * Occupation d'un séjour en minutes : de l'arrivée (date + heure d'arrivée) jusqu'au départ
 * (date + heure de départ) augmenté du temps de nettoyage.
 */
export function occupation({ start, end, checkIn = "14:00", checkOut = "12:00", cleaning = 0 }) {
  const day = (d) => Date.parse(`${d}T00:00:00Z`) / 60_000;
  return [day(start) + toMinutes(checkIn), day(end) + toMinutes(checkOut) + Number(cleaning || 0)];
}
/** Deux séjours se chevauchent-ils, nettoyage compris ? */
export function overlaps(a, b) {
  const [a1, a2] = occupation(a), [b1, b2] = occupation(b);
  return a1 < b2 && b1 < a2;
}
