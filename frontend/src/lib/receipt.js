// Reçu de réservation : une page A4 imprimable (ou enregistrable en PDF), aux couleurs du service.
import { PLATFORMS } from "@/config/platforms";
import { toISODate } from "@shared/format.js";

const esc = (s) => String(s ?? "").replace(/[&<>"']/g, (c) => `&#${c.charCodeAt(0)};`);
const METHODS = { ORANGE: "Orange Money", MTN: "MTN Mobile Money", CARD: "Carte bancaire", CASH: "Espèces, sur place", WALLET: "Porte-monnaie" };
const STAMP = { PAID: "Payé", CONFIRMED: "Confirmé", COMPLETED: "Séjour terminé" };

/** Ouvre le reçu dans un nouvel onglet et lance l'impression. */
export function printReceipt(b, user, { t, money, date, lang }) {
  const p = PLATFORMS[b.platform], c = p.theme.primary, a = p.theme.accent;
  const number = `HH-${b.createdAt.slice(0, 4)}-${String(b.id).padStart(6, "0")}`;
  const share = b.platform === "room-renting";
  const left = Math.max(0, (b.total ?? 0) - b.paid);
  const row = (k, v, cls = "") => `<tr class="${cls}"><td>${esc(k)}</td><td>${esc(v)}</td></tr>`;
  const units = b.units?.length > 1 ? b.units.map((u) => u.title).join(", ") : "";
  const html = `<!doctype html><html lang="${lang}"><head><meta charset="utf-8"><title>${esc(t("Reçu"))} ${number}</title>
<style>
  @page { size: A4; margin: 14mm; }
  * { box-sizing: border-box; }
  body { margin: 0; font: 13px/1.5 "Inter", system-ui, -apple-system, "Segoe UI", sans-serif; color: #1f2937; background: #f3f4f6; }
  .page { max-width: 780px; margin: 24px auto; background: #fff; border-radius: 14px; overflow: hidden; box-shadow: 0 10px 40px rgba(0,0,0,.08); }
  header { background: ${c}; color: #fff; padding: 28px 36px; display: flex; justify-content: space-between; align-items: flex-start; gap: 24px; }
  .brand { font: 600 22px/1.1 Georgia, serif; letter-spacing: .2px; }
  .brand small { display: block; font: 500 11px/1.6 system-ui, sans-serif; letter-spacing: .18em; text-transform: uppercase; opacity: .8; margin-top: 6px; }
  .doc { text-align: right; }
  .doc h1 { margin: 0; font: 600 13px/1 system-ui, sans-serif; letter-spacing: .2em; text-transform: uppercase; opacity: .85; }
  .doc p { margin: 8px 0 0; font-size: 20px; font-weight: 700; letter-spacing: .5px; }
  .doc span { display: block; font-size: 12px; opacity: .85; margin-top: 2px; }
  .band { height: 5px; background: ${a}; }
  main { padding: 30px 36px 10px; }
  .grid { display: grid; grid-template-columns: 1fr 1fr; gap: 18px; margin-bottom: 26px; }
  .box { border: 1px solid #e5e7eb; border-radius: 10px; padding: 14px 16px; }
  .box h2 { margin: 0 0 8px; font-size: 10.5px; letter-spacing: .16em; text-transform: uppercase; color: ${c}; }
  .box p { margin: 0; } .box .strong { font-weight: 600; font-size: 14px; color: #111827; }
  h3 { margin: 0 0 10px; font-size: 10.5px; letter-spacing: .16em; text-transform: uppercase; color: ${c}; }
  table { width: 100%; border-collapse: collapse; margin-bottom: 24px; }
  td { padding: 9px 0; border-bottom: 1px solid #f0f0f0; vertical-align: top; }
  td:last-child { text-align: right; font-weight: 500; }
  tr.total td { border-top: 2px solid ${c}; border-bottom: 0; padding-top: 12px; font-size: 16px; font-weight: 700; color: #111827; }
  tr.muted td { color: #6b7280; font-size: 12px; }
  tr.due td { color: #b45309; font-weight: 600; }
  .stamp { display: inline-block; border: 2px solid #059669; color: #059669; border-radius: 6px; padding: 3px 10px; font-weight: 700; font-size: 11px; letter-spacing: .18em; text-transform: uppercase; transform: rotate(-3deg); }
  .note { background: #f9fafb; border-radius: 10px; padding: 12px 16px; font-size: 12px; color: #4b5563; margin-bottom: 22px; }
  footer { display: flex; justify-content: space-between; gap: 20px; padding: 18px 36px 26px; border-top: 1px solid #e5e7eb; font-size: 11px; color: #6b7280; }
  .actions { text-align: center; margin: 0 0 30px; } .actions button { background: ${c}; color: #fff; border: 0; border-radius: 8px; padding: 10px 18px; font: 600 13px system-ui; cursor: pointer; }
  @media print { body { background: #fff; } .page { margin: 0; box-shadow: none; border-radius: 0; } .actions { display: none; } header, .band, tr.total td { -webkit-print-color-adjust: exact; print-color-adjust: exact; } }
</style></head><body>
<div class="page">
  <header>
    <div class="brand">Housing and Hosting<small>${esc(p.name)} · ${esc(t(p.hero.eyebrow))}</small></div>
    <div class="doc"><h1>${esc(t("Reçu de réservation"))}</h1><p>${number}</p><span>${esc(t("Émis le {d}", { d: date(toISODate(new Date())) }))}</span></div>
  </header>
  <div class="band"></div>
  <main>
    <div class="grid">
      <div class="box"><h2>${esc(t("Voyageur"))}</h2><p class="strong">${esc(`${user.firstName} ${user.lastName}`)}</p><p>${esc(user.email)}</p>${user.phone ? `<p>${esc(user.phone)}</p>` : ""}</div>
      <div class="box"><h2>${esc(t(b.platform === "hotelhub" ? "Établissement" : "Hôte"))}</h2><p class="strong">${esc(b.host)}</p><p>${esc(b.city)}</p>${b.location?.address ? `<p>${esc(b.location.address)}</p>` : ""}${b.location?.phone ? `<p>${esc(b.location.phone)}</p>` : ""}</div>
    </div>
    <h3>${esc(t("Séjour"))}</h3>
    <table>
      ${row(t("Logement"), t(b.title))}
      ${units ? row(t("Chambres"), units) : ""}
      ${row(t("Arrivée"), `${date(b.startDate, { weekday: "long", day: "numeric", month: "long", year: "numeric" })}${b.checkIn ? ` · ${t("dès {h}", { h: b.checkIn })}` : ""}`)}
      ${row(t("Départ"), `${date(b.endDate, { weekday: "long", day: "numeric", month: "long", year: "numeric" })}${b.checkOut ? ` · ${t("avant {h}", { h: b.checkOut })}` : ""}`)}
      ${row(t("Durée"), t("{n} nuit(s)", { n: b.nights }))}
      ${row(t("Voyageurs"), b.guests)}
      ${b.arrivalTime ? row(t("Heure d'arrivée prévue"), b.arrivalTime) : ""}
    </table>
    <h3>${esc(t("Paiement"))}</h3>
    <table>
      ${b.total !== null ? row(`${t(share ? "Participation aux charges" : "Prix par nuit")} × ${b.nights}`, `${money(b.perNight)} × ${b.nights}`, "muted") : ""}
      ${b.total !== null ? row(t("Total du séjour"), money(b.total), "total") : row(t("Type"), t("Accueil offert"))}
      ${b.paid > 0 ? row(t("Déjà payé"), money(b.paid)) : ""}
      ${b.payMethod ? row(t("Moyen de paiement"), t(METHODS[b.payMethod] ?? b.payMethod)) : ""}
      ${b.refund > 0 ? row(t("Remboursé"), `− ${money(b.refund)}`) : ""}
      ${left > 0 ? row(t(b.payMethod === "CASH" ? "À régler sur place" : "Reste à régler à l'arrivée"), money(left), "due") : ""}
    </table>
    ${share ? `<div class="note">${esc(t("Ce n'est pas un loyer : ce montant aide votre hôte à couvrir l'eau, l'électricité et les repas partagés."))}</div>` : ""}
    ${b.policy ? `<div class="note"><strong>${esc(t("Annulation :"))}</strong> ${esc(b.policy)}</div>` : ""}
    <p><span class="stamp">${esc(t(STAMP[b.status] ?? "Réservé"))}</span></p>
  </main>
  <footer><span>Housing and Hosting · ${esc(t("Hôtels, maisons et chambres d'hôtes au Cameroun, avec un seul compte."))}</span><span>${esc(t("Document généré électroniquement, valable sans signature."))}</span></footer>
</div>
<p class="actions"><button onclick="print()">${esc(t("Imprimer ou enregistrer en PDF"))}</button></p>
</body></html>`;
  const url = URL.createObjectURL(new Blob([html], { type: "text/html" }));
  const w = window.open(url);
  w?.addEventListener("load", () => w.print());
  setTimeout(() => URL.revokeObjectURL(url), 60_000);
}
