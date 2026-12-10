// Réservation : une seule fiche pour hôtel, privatisation, maison, chambre(s).
// Chambres d'hôtes : 1. dates et message, 2. récapitulatif (le montant n'apparaît qu'ici), 3. demande envoyée.
import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { api } from "@/services/api";
import { getPlatform } from "@/config/platforms";
import { addDays, toISODate } from "@shared/format.js";
import { quote } from "@shared/pricing.js";
import { usePrefs } from "@/lib/prefs";
import { useAuth } from "@/hooks/auth";
import { useAction } from "@/hooks/useAction";
import { Button } from "@/design-system/ui/Button";
import { FileInput, Input, Select, Textarea } from "@/design-system/ui/Form";
import { Alert, Card, Price } from "@/design-system/ui/primitives";
import { Modal } from "@/design-system/ui/Modal";
import { Avatar } from "@/design-system/ui/Avatar";
import { Icon } from "@/design-system/ui/Icon";
import { IdentityCheck } from "./Identity";

/** Récapitulatif avant d'envoyer la demande : on rappelle tout ce que le séjour apporte, puis le montant. */
function Recap({ offer, host, form, rooms, q, onBack, onSend, busy }) {
  const { t, money, date } = usePrefs();
  const perks = [...offer.extras.map((x) => x.title), ...offer.amenities.slice(0, 4)].slice(0, 5);
  return (
    <div className="grid gap-5">
      <button type="button" onClick={onBack} className="inline-flex w-fit items-center gap-1.5 text-sm text-muted hover:text-ink"><Icon name="back" size={15} />{t("Modifier")}</button>
      <div>
        <p className="text-xs font-semibold tracking-[0.18em] text-accent uppercase">{t("Votre séjour")}</p>
        <p className="mt-1 font-display text-2xl text-ink">{t("Chez {name}", { name: host?.name ?? offer.host })}</p>
      </div>
      {host && <div className="flex items-center gap-3 rounded-control bg-surface-alt p-3"><Avatar src={host.avatar} name={host.name} size="size-12" /><p className="text-sm text-ink">{t("{name} vous attend et a hâte de partager son quotidien avec vous.", { name: host.name })}{host.verified && <span className="mt-0.5 flex items-center gap-1 text-xs text-primary"><Icon name="badge-check" size={13} />{t("Identité vérifiée")}</span>}</p></div>}
      <ul className="grid gap-1.5 text-sm text-ink">
        <li className="flex items-center gap-2"><Icon name="calendar" size={16} className="text-primary" />{date(form.startDate)} → {date(form.endDate)} · {t("{n} nuit(s)", { n: q.nights })}</li>
        <li className="flex items-center gap-2"><Icon name="users" size={16} className="text-primary" />{t("{n} voyageur(s)", { n: form.guests })}{rooms && ` · ${rooms}`}</li>
        <li className="flex items-center gap-2"><Icon name="clock" size={16} className="text-primary" />{t("Arrivée dès {a}, départ avant {b}", { a: offer.checkIn, b: offer.checkOut })}</li>
      </ul>
      {perks.length > 0 && <div><p className="mb-2 text-sm font-semibold text-ink">{t("Ce qui vous attend")}</p><ul className="grid gap-1.5 text-sm text-ink">{perks.map((p) => <li key={p} className="flex items-start gap-2"><Icon name="heart" size={15} className="mt-0.5 shrink-0 text-accent" />{t(p)}</li>)}</ul></div>}
      <div className="rounded-card border-2 border-primary/30 bg-card p-4">
        <div className="flex items-end justify-between gap-3"><span className="text-sm text-ink">{t("Participation aux charges")}<span className="block text-xs text-muted">{q.perNight ? `${money(q.perNight)} × ${t("{n} nuit(s)", { n: q.nights })}` : t("Accueil offert par votre hôte")}</span></span><span className="font-display text-2xl font-semibold text-primary">{q.total ? money(q.total) : t("Gratuit")}</span></div>
        <p className="mt-3 border-t border-line pt-3 text-xs text-muted">{t("Ce n'est pas un loyer : ce montant aide votre hôte à couvrir l'eau, l'électricité et les repas partagés.")}</p>
      </div>
      <ol className="grid gap-2 text-xs text-muted">
        {["Votre hôte a 24 h pour accepter votre demande.", "Vous avez ensuite 24 h pour payer et confirmer.", "L'adresse exacte vous est donnée dès la confirmation."].map((s, i) => <li key={s} className="flex gap-2"><span className="grid size-5 shrink-0 place-items-center rounded-full bg-surface-alt font-semibold text-ink">{i + 1}</span>{t(s)}</li>)}
      </ol>
      {!q.free && <Alert>{t("Ce logement vient d'être réservé sur une partie de ces dates.")}</Alert>}
      <Button size="lg" block loading={busy} disabled={!q.free} icon="send" onClick={onSend}>{t("Envoyer ma demande")}</Button>
    </div>
  );
}

export function BookingWidget({ offer, hotel, host, rooms = [], privatization, initial = {} }) {
  const platform = getPlatform(privatization ? "hotelhub" : offer.platform);
  const { t, money, date } = usePrefs();
  const { user, requireAuth } = useAuth();
  const navigate = useNavigate();
  const [run, busy] = useAction();
  const today = toISODate(new Date());
  const [f, setF] = useState({ startDate: initial.from || addDays(today, 1), endDate: initial.to || addDays(initial.from || today, 3), guests: 1, arrivalTime: "", note: "" });
  const [mode, setMode] = useState("whole");
  const [roomIds, setRoomIds] = useState([]);
  const [files, setFiles] = useState([]);
  const [recap, setRecap] = useState(null);
  const [identity, setIdentity] = useState(false);
  const house = offer?.kind === "house";
  const chosen = house && mode === "rooms" ? rooms.filter((r) => roomIds.includes(r.id)) : rooms;
  const capacity = privatization ? privatization.capacity : house ? Math.max(1, chosen.reduce((s, r) => s + r.capacity, 0)) : offer.capacity;
  const price = privatization ? privatization.price : offer.price;
  const q = price !== null ? quote(price, f.startDate, f.endDate) : null;
  const request = platform.rules.answerHours > 0;
  const set = (k) => (e) => { setRecap(null); setF({ ...f, [k]: e.target.value }); };

  if (offer?.canEdit) return <Card className="p-6"><p className="mb-4 text-sm text-muted">{t("C'est votre annonce.")}</p><Button href="/gestion" block>{t("Espace gestion")}</Button></Card>;
  if (user && user.role !== "CLIENT") return <Card className="p-6 text-sm text-muted">{t("Seuls les comptes voyageurs peuvent réserver.")}</Card>;
  if (offer && !offer.free && offer.status !== "active") return <Card className="p-6"><Alert tone="info">{t("Ce logement n'est pas disponible")}</Alert></Card>;

  const body = () => ({ ...f, guests: Number(f.guests), attachments: files, ...(privatization ? { mode: "privatization", hotelId: hotel.id } : { offerId: offer.id, mode: house ? mode : "single", roomIds }) });
  const book = async () => {
    const r = await run(() => api.post("/bookings", body()));
    if (r) navigate(request ? `/compte?nouvelle=${r.booking.id}` : `/paiement/${r.booking.id}`);
  };
  function submit(e) {
    e.preventDefault();
    requireAuth(async (u) => {
      // Première réservation : identité vérifiée d'abord.
      if (u.idStatus !== "APPROVED") return setIdentity(true);
      if (!request) return book();
      const r = await run(() => api.post("/bookings/quote", body()));
      if (r) setRecap(r);
    }, "Connectez-vous ou créez votre compte pour réserver.");
  }
  const modal = <Modal open={identity} onClose={() => setIdentity(false)} title={t("Vérification d'identité")} wide><IdentityCheck onSent={() => {}} /></Modal>;
  if (recap) return <Card className="p-6 shadow-lg max-lg:border-0 max-lg:p-0 max-lg:shadow-none"><Recap offer={offer} host={host} form={f} q={recap} rooms={house ? (mode === "whole" ? t("La maison entière") : chosen.map((r) => r.title).join(", ")) : null} busy={busy} onBack={() => setRecap(null)} onSend={book} />{modal}</Card>;
  return (
    <Card className="p-6 shadow-lg max-lg:border-0 max-lg:p-0 max-lg:shadow-none">
      {price !== null ? <Price amount={price} unit={t("nuit")} size="lg" /> : <p className="font-display text-2xl font-semibold text-primary">{t(request ? "Séjourner chez l'habitant" : "Réservez votre séjour")}</p>}
      {request && <p className="mt-2 text-sm text-muted">{t("Présentez-vous à votre hôte : il a 24 h pour vous répondre. Vous verrez le récapitulatif complet avant d'envoyer votre demande.")}</p>}
      <form onSubmit={submit} className="mt-5 grid gap-4">
        {house && (
          <fieldset className="grid gap-2 text-sm text-ink">
            <legend className="mb-1 text-xs font-semibold uppercase">{t("Que souhaitez-vous ?")}</legend>
            {[["whole", "La maison entière"], ["rooms", "Choisir des chambres"]].map(([v, l]) => <label key={v} className="flex items-center gap-2"><input type="radio" name="mode" checked={mode === v} onChange={() => setMode(v)} />{t(l)}</label>)}
            {mode === "rooms" && rooms.map((r) => <label key={r.id} className="ml-6 flex items-center gap-2"><input type="checkbox" disabled={!r.free} checked={roomIds.includes(r.id)} onChange={(e) => setRoomIds(e.target.checked ? [...roomIds, r.id] : roomIds.filter((x) => x !== r.id))} />{r.title}</label>)}
          </fieldset>
        )}
        <div className="grid grid-cols-2 gap-3">
          <Input label={t("Arrivée")} type="date" min={today} value={f.startDate} onChange={(e) => setF({ ...f, startDate: e.target.value, endDate: e.target.value >= f.endDate ? addDays(e.target.value || today, 1) : f.endDate })} required />
          <Input label={t("Départ")} type="date" min={addDays(f.startDate || today, 1)} value={f.endDate} onChange={set("endDate")} required />
        </div>
        <Select label={t("Voyageurs")} value={String(Math.min(f.guests, capacity))} onChange={set("guests")} options={Array.from({ length: Math.min(capacity, 60) }, (_, i) => ({ value: String(i + 1), label: String(i + 1) }))} />
        {hotel && <Input label={t("Heure d'arrivée")} type="time" value={f.arrivalTime} onChange={set("arrivalTime")} required hint={t("Réception ouverte de {a} à {b}", { a: hotel.receptionOpen, b: hotel.receptionClose })} />}
        {request && <Textarea label={t("Présentez-vous à votre hôte")} rows={3} value={f.note} onChange={set("note")} />}
        {request && user && <FileInput label={t("Photos (facultatif)")} value={files} onChange={setFiles} max={5} isPrivate />}
        {offer?.validFrom && <p className="text-xs text-muted">{t("Proposé du {a} au {b}", { a: date(offer.validFrom), b: date(offer.validTo) })}</p>}
        {(offer || hotel) && <p className="text-xs text-muted">{t("Arrivée dès {a}, départ avant {b}", { a: (offer ?? hotel).checkIn, b: (offer ?? hotel).checkOut })}</p>}
        {q && <p className="flex justify-between border-t border-line pt-4 font-semibold text-ink"><span>{t("Total pour {n} nuit(s)", { n: q.nights })}</span><span>{money(q.total)}</span></p>}
        {hotel?.cancellationPolicy && <p className="text-xs text-muted"><strong>{t("Annulation :")}</strong> {hotel.cancellationPolicy}</p>}
        {user && user.idStatus !== "APPROVED" && <p className="flex items-start gap-1.5 text-xs text-muted"><Icon name="shield" size={14} className="mt-0.5 shrink-0 text-primary" />{t(user.idStatus === "PENDING" ? "Votre identité est en cours de vérification : vous pourrez réserver dès qu'elle sera validée." : "Avant votre première réservation, nous vérifions votre identité (pièce + courte vidéo).")}</p>}
        <Button type="submit" size="lg" block loading={busy} disabled={house && mode === "rooms" && !roomIds.length}>{t(privatization ? "Privatiser l'hôtel" : request ? "Continuer" : platform.bookingCta)}</Button>
      </form>
      {modal}
    </Card>
  );
}
