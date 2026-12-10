// Espace voyageur : réservations des 3 services, favoris, avis, messages, porte-monnaie, profil.
import { useEffect, useState } from "react";
import { Link, Navigate, useSearchParams } from "react-router-dom";
import { PLATFORMS, PLATFORM_IDS } from "@/config/platforms";
import { INTERESTS } from "@shared/price-units.js";
import { addDays, toISODate } from "@shared/format.js";
import { api } from "@/services/api";
import { usePrefs } from "@/lib/prefs";
import { printReceipt } from "@/lib/receipt";
import { useAuth } from "@/hooks/auth";
import { useAction } from "@/hooks/useAction";
import { useAsync } from "@/hooks/useAsync";
import { ThemeScope } from "@/theme/ThemeScope";
import { PageShell } from "@/design-system/patterns/PageShell";
import { Workspace } from "@/design-system/patterns/Workspace";
import { OfferGrid } from "@/design-system/patterns/OfferCard";
import { ReviewList, ReviewModal } from "@/design-system/patterns/Reviews";
import { Inbox } from "@/design-system/patterns/Chat";
import { Modal } from "@/design-system/ui/Modal";
import { Button } from "@/design-system/ui/Button";
import { Chips, FileInput, Input, Select, Textarea } from "@/design-system/ui/Form";
import { useConfirm } from "@/design-system/ui/Confirm";
import { Avatar } from "@/design-system/ui/Avatar";
import { IdentityCheck } from "@/design-system/patterns/Identity";
import { nightsBetween } from "@shared/pricing.js";
import { Alert, Badge, Card, EmptyState, Skeleton, Stat, StatusBadge, Table } from "@/design-system/ui/primitives";
import { Icon } from "@/design-system/ui/Icon";

export function Countdown({ to, label = "Réponse avant {h} h {m} min {s} s" }) {
  const { t } = usePrefs();
  const [now, setNow] = useState(Date.now());
  useEffect(() => { const id = setInterval(() => setNow(Date.now()), 1000); return () => clearInterval(id); }, []);
  const s = Math.max(0, Math.floor((new Date(to) - now) / 1000));
  return <span className="text-sm font-medium text-accent">{t(label, { h: Math.floor(s / 3600), m: Math.floor((s % 3600) / 60), s: s % 60 })}</span>;
}
function Modify({ booking, onClose, onDone }) {
  const { t } = usePrefs();
  const [f, setF] = useState(booking);
  const [run, busy] = useAction();
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value });
  return (
    <Modal open onClose={onClose} title={t("Modifier la réservation")}>
      <form className="grid gap-4" onSubmit={async (e) => { e.preventDefault(); if (await run(() => api.post(`/bookings/${booking.id}`, { action: "modify", startDate: f.startDate, endDate: f.endDate, guests: Number(f.guests) }), "Réservation modifiée")) onDone(); }}>
        <div className="grid grid-cols-2 gap-3"><Input label={t("Arrivée")} type="date" min={toISODate(new Date())} value={f.startDate} onChange={set("startDate")} /><Input label={t("Départ")} type="date" min={addDays(f.startDate, 1)} value={f.endDate} onChange={set("endDate")} /></div>
        <Input label={t("Voyageurs")} type="number" min="1" value={f.guests} onChange={set("guests")} /><Button type="submit" loading={busy}>{t("Enregistrer")}</Button>
      </form>
    </Modal>
  );
}
/** Montant remboursé si le voyageur annule aujourd'hui (même règle que l'API). */
function refundIfCancelled(b, rules) {
  if (!b.paid || !PLATFORMS[b.platform].rules.wallet || !rules) return null;
  const days = nightsBetween(toISODate(new Date()), b.startDate);
  const pct = days >= rules.fullDays ? 100 : days >= rules.partialDays ? rules.partialPct : 0;
  return { pct, amount: Math.round((b.paid * pct) / 100), days };
}
function BookingCard({ b, isNew, reload, onReview }) {
  const prefs = usePrefs();
  const { t, money, date, refund } = prefs;
  const { user } = useAuth();
  const confirm = useConfirm();
  const [run, busy] = useAction();
  const [edit, setEdit] = useState(false);
  const p = PLATFORMS[b.platform];
  const active = ["PENDING", "UNPAID", "PAID", "CONFIRMED"].includes(b.status);
  const cancel = async () => {
    const back = refundIfCancelled(b, refund);
    const row = (l, v, strong) => <p className="flex justify-between gap-3 py-1"><span className="text-muted">{l}</span><span className={strong ? "font-semibold" : ""}>{v}</span></p>;
    const ok = await confirm({
      tone: "danger", icon: "calendar", title: "Annuler cette réservation ?", confirmLabel: "Oui, annuler", cancelLabel: "Garder ma réservation",
      message: t("{title}, du {a} au {b}.", { title: t(b.title), a: date(b.startDate), b: date(b.endDate) }),
      details: (
        <div className="divide-y divide-line">
          {b.paid > 0 && row(t("Déjà payé"), money(b.paid))}
          {back && row(t("Remboursé ({p} %)", { p: back.pct }), money(back.amount), true)}
          {back && <p className="pt-2 text-xs text-muted">{t("Remboursement total jusqu'à {f} jours avant l'arrivée, {p} % jusqu'à {d} jours, rien ensuite. Il arrive dans votre porte-monnaie.", { f: refund.fullDays, p: refund.partialPct, d: refund.partialDays })}</p>}
          {b.policy && <p className="pt-2 text-xs text-muted"><strong>{t("Politique de l'hôtel :")}</strong> {b.policy}</p>}
          {!b.paid && <p className="text-xs text-muted">{t("Rien n'a encore été payé : l'annulation est gratuite.")}</p>}
        </div>
      ),
      input: { label: "Motif (facultatif)", placeholder: "Un mot pour votre hôte" },
    });
    if (ok && (await run(() => api.post(`/bookings/${b.id}`, { action: "cancel", reason: ok.value || undefined }), "Réservation annulée"))) reload();
  };
  const request = p.rules.answerHours > 0;
  return (
    <ThemeScope platform={b.platform} as="article">
      <div className={`flex flex-col overflow-hidden rounded-card border bg-card sm:flex-row ${isNew ? "border-primary ring-2 ring-primary/30" : "border-line"}`}>
        <img src={b.image} alt="" className="h-40 w-full object-cover sm:h-auto sm:w-52" />
        <div className="flex min-w-0 flex-1 flex-col gap-2 p-4 sm:p-5">
          <div className="flex flex-wrap gap-2"><Badge tone="primary" icon={p.logo}>{p.name}</Badge><StatusBadge status={b.status} />{isNew && <Badge tone="accent">{t("Nouvelle")}</Badge>}</div>
          <Link to={b.offerId ? `/${b.platform}/offres/${b.offerId}` : `/hotelhub/hotels/${b.hotelId}`} className="font-display text-xl font-semibold text-ink hover:text-primary">{t(b.title)}</Link>
          <p className="text-sm text-muted">{b.host} · {b.city}{b.mode === "rooms" && ` · ${b.units.map((u) => u.title).join(", ")}`}{b.mode === "whole" && ` · ${t("La maison entière")}`}</p>
          <p className="flex flex-wrap gap-x-4 text-sm text-ink"><span>{date(b.startDate)} → {date(b.endDate)}</span><span>{t("{n} nuit(s)", { n: b.nights })}</span><span>{t("{n} voyageur(s)", { n: b.guests })}</span>{b.arrivalTime && <span>{t("Arrivée à {h}", { h: b.arrivalTime })}</span>}</p>
          {b.status === "PENDING" && b.expiresAt && <Countdown to={b.expiresAt} />}
          {b.status === "UNPAID" && b.expiresAt && <p className="rounded-control bg-surface-alt p-3 text-sm text-ink"><strong>{t("Votre hôte a accepté !")}</strong> <Countdown to={b.expiresAt} label="Payez dans les {h} h {m} min {s} s pour confirmer." /></p>}
          {b.location && b.platform !== "hotelhub" && <p className="flex items-start gap-1.5 text-sm text-ink"><Icon name="pin" size={15} className="mt-0.5 shrink-0 text-primary" /><span><strong>{t("Adresse :")}</strong> {[b.location.address, b.location.district, b.city].filter(Boolean).join(", ")}{b.location.lat != null && <> · <a className="text-primary underline" target="_blank" rel="noreferrer" href={`https://www.openstreetmap.org/?mlat=${b.location.lat}&mlon=${b.location.lng}#map=17/${b.location.lat}/${b.location.lng}`}>{t("Voir sur la carte")}</a></>}</span></p>}
          {b.reason && <p className="text-sm text-muted">{t("Motif :")} {t(b.reason)}</p>}
          {b.total !== null && <p className="text-sm text-ink"><strong>{money(b.total)}</strong>{b.paid > 0 && b.paid < b.total && <> · {t("payé {a}, reste {b} à l'arrivée", { a: money(b.paid), b: money(b.total - b.paid) })}</>}{b.payMethod === "CASH" && <> · {t("à régler sur place")}</>}{b.refund > 0 && <> · {t("remboursé {a}", { a: money(b.refund) })}</>}</p>}
          <div className="mt-auto flex flex-wrap gap-2 pt-2">
            {b.status === "UNPAID" && <Button size="sm" href={`/paiement/${b.id}`} icon="credit-card">{t("Payer")}</Button>}
            {(b.status === "PENDING" || (b.status === "UNPAID" && !request)) && <Button size="sm" variant="outline" icon="edit" onClick={() => setEdit(true)}>{t("Modifier")}</Button>}
            {b.canReview && <Button size="sm" variant="accent" icon="star" onClick={() => onReview(b)}>{t("Donner mon avis")}</Button>}
            {b.contactId && b.contactId !== user.id && <Button size="sm" variant="ghost" icon="message" href={`/compte?tab=messages&contact=${b.contactId}`}>{t("Écrire")}</Button>}
            {["PAID", "CONFIRMED", "COMPLETED"].includes(b.status) && <Button size="sm" variant="ghost" icon="download" onClick={() => printReceipt(b, user, prefs)}>{t("Reçu")}</Button>}
            {active && <Button size="sm" variant="ghost" loading={busy} onClick={cancel}>{t("Annuler")}</Button>}
          </div>
        </div>
      </div>
      {edit && <Modify booking={b} onClose={() => setEdit(false)} onDone={() => { setEdit(false); reload(); }} />}
    </ThemeScope>
  );
}
function Bookings({ newId }) {
  const { t, date } = usePrefs();
  const { data, error, reload } = useAsync(() => api.get("/bookings"), "mine");
  const [tab, setTab] = useState("all");
  const [status, setStatus] = useState("");
  const [review, setReview] = useState(null);
  if (error && !data) return <Alert>{t(error.message)}</Alert>;
  if (!data) return <Skeleton className="h-44" />;
  const all = data.bookings, today = toISODate(new Date());
  if (!all.length) return <EmptyState icon="calendar" title={t("Aucune réservation pour l'instant")} action={<div className="flex flex-wrap justify-center gap-2">{PLATFORM_IDS.map((id) => <Button key={id} href={`/${id}`} variant="outline" size="sm">{PLATFORMS[id].name}</Button>)}</div>} />;
  const live = (b) => ["PENDING", "UNPAID", "PAID", "CONFIRMED"].includes(b.status);
  const next = all.filter((b) => live(b) && b.startDate >= today).sort((a, b) => (a.startDate > b.startDate ? 1 : -1))[0];
  const list = all.filter((b) => (tab === "all" || b.platform === tab) && (!status || b.status === status));
  const card = (b) => <BookingCard key={b.id} b={b} isNew={b.id === newId} reload={reload} onReview={setReview} />;
  return (
    <div className="grid gap-5">
      <div className="grid grid-cols-3 gap-2 sm:gap-4"><Stat icon="calendar" label={t("Prochain séjour")} value={next ? date(next.startDate) : <span className="text-sm font-normal text-muted">{t("Aucun séjour prévu pour le moment")}</span>} /><Stat icon="moon" label={t("Nuits réservées")} value={all.filter((b) => !["CANCELLED", "REFUSED", "EXPIRED"].includes(b.status)).reduce((s, b) => s + b.nights, 0)} /><Stat icon="star" label={t("Avis à donner")} value={all.filter((b) => b.canReview).length} /></div>
      <div className="-mx-4 flex gap-2 overflow-x-auto px-4 [scrollbar-width:none] sm:mx-0 sm:flex-wrap sm:px-0">
        {["all", ...PLATFORM_IDS].map((id) => <button key={id} type="button" aria-pressed={tab === id} onClick={() => setTab(id)} className={`min-h-10 shrink-0 rounded-full border px-4 py-2 text-sm ${tab === id ? "border-primary bg-primary text-on-primary" : "border-line bg-card text-ink"}`}>{id === "all" ? t("Toutes") : PLATFORMS[id].name} ({id === "all" ? all.length : all.filter((b) => b.platform === id).length})</button>)}
        <div className="w-44 shrink-0 sm:ml-auto"><Select aria-label={t("Statut")} placeholder={t("Tous les statuts")} value={status} onChange={(e) => setStatus(e.target.value)} options={[["PENDING", "En attente"], ["UNPAID", "À payer"], ["PAID", "Payée, en attente"], ["CONFIRMED", "Confirmée"], ["COMPLETED", "Terminée"], ["CANCELLED", "Annulée"]].map(([value, l]) => ({ value, label: t(l) }))} /></div>
      </div>
      {list.filter(live).map(card)}
      {list.some((b) => !live(b)) && <h2 className="mt-4 font-display text-2xl text-ink">{t("Séjours passés ou annulés")}</h2>}
      {list.filter((b) => !live(b)).map(card)}
      <ReviewModal booking={review} onClose={() => setReview(null)} onDone={() => { setReview(null); reload(); }} />
    </div>
  );
}
function Favorites() {
  const { t } = usePrefs();
  const { favorites } = useAuth();
  const { data } = useAsync(() => api.get("/favorites"), "fav");
  const items = data?.items.filter((o) => favorites.has(o.id));
  if (items && !items.length) return <EmptyState icon="heart" title={t("Aucun favori")} text={t("Touchez le cœur d'une annonce pour la retrouver ici.")} />;
  return <div className="grid gap-8">{PLATFORM_IDS.filter((id) => items?.some((o) => o.platform === id)).map((id) => <ThemeScope key={id} platform={id}><h2 className="mb-4 font-display text-2xl text-ink">{PLATFORMS[id].name}</h2><OfferGrid offers={items.filter((o) => o.platform === id)} /></ThemeScope>)}</div>;
}
const PAY_LABEL = { ORANGE: "Orange Money", MTN: "MTN Mobile Money", CARD: "Carte bancaire", CASH: "Espèces", WALLET: "Porte-monnaie" };
const WALLET_LABEL = { RECHARGE: "Recharge", RETRAIT: "Retrait", PAIEMENT: "Paiement", REMBOURSEMENT: "Remboursement", GAIN_HOTE: "Gain réservation", REMBOURSEMENT_CLIENT: "Remboursement à un client" };
/** Paiements : à payer, en cours, historique ; et le solde du porte-monnaie (remboursements, gains). */
export function Payments() {
  const { t, money, date } = usePrefs();
  const { data, reload } = useAsync(() => api.get("/payments"), "payments");
  const [amount, setAmount] = useState("");
  const [run, busy] = useAction();
  const move = async (m, msg) => { if (await run(() => api.post(`/wallet/${m}`, { amount: Number(amount) }), msg)) { setAmount(""); reload(); } };
  if (!data) return <Skeleton className="h-64" />;
  const title = (b) => <span className="flex items-center gap-2"><Badge tone="primary">{PLATFORMS[b.platform].name}</Badge>{t(b.title)}</span>;
  const total = data.pending.reduce((s, b) => s + b.total, 0);
  return (
    <div className="grid gap-8">
      <div className="grid grid-cols-1 gap-2 sm:grid-cols-3 sm:gap-4">
        <Stat icon="hourglass" label={t("À payer")} value={money(total)} />
        <Stat icon="clock" label={t("Paiements en cours")} value={data.ongoing.length} />
        <Stat icon="wallet" label={t("Solde du porte-monnaie")} value={money(data.balance)} />
      </div>
      <section>
        <h2 className="mb-3 font-display text-2xl text-ink">{t("En attente de paiement")}</h2>
        {!data.pending.length ? <p className="rounded-card border border-dashed border-line p-5 text-sm text-muted">{t("Aucun paiement en attente.")}</p> : (
          <ul className="grid gap-3">{data.pending.map((b) => (
            <li key={b.id}><ThemeScope platform={b.platform}><Card className="flex flex-wrap items-center gap-4 p-4">
              <img src={b.image} alt="" className="size-16 rounded-control object-cover" />
              <div className="min-w-0 flex-1 text-sm"><p className="font-semibold text-ink">{t(b.title)}</p><p className="text-muted">{date(b.startDate)} → {date(b.endDate)}</p>{b.expiresAt && <Countdown to={b.expiresAt} label="À payer dans les {h} h {m} min {s} s" />}</div>
              <p className="font-display text-xl text-ink">{money(b.total)}</p>
              <Button size="sm" icon="credit-card" href={`/paiement/${b.id}`}>{t("Payer")}</Button>
            </Card></ThemeScope></li>
          ))}</ul>
        )}
      </section>
      {data.ongoing.length > 0 && (
        <section>
          <h2 className="mb-3 font-display text-2xl text-ink">{t("Paiements en cours")}</h2>
          <Table empty="" head={[t("Séjour"), t("Montant"), t("Déjà payé"), t("Où en est-on ?")]} rows={data.ongoing.map((b) => ({ key: b.id, cells: [title(b), money(b.total), money(b.paid), t(b.status === "PAID" ? "Payé, en attente de l'acceptation de l'hôtel" : b.status === "PENDING" ? "Demande envoyée : paiement après l'accord de l'hôte" : b.payMethod === "CASH" ? "À régler sur place" : "Reste {a} à régler à l'arrivée", { a: money(b.total - b.paid) })] }))} />
        </section>
      )}
      <section>
        <h2 className="mb-3 font-display text-2xl text-ink">{t("Historique des paiements")}</h2>
        <Table empty={t("Aucun paiement pour l'instant")} head={[t("Date"), t("Séjour"), t("Moyen"), t("Montant"), t("Statut")]} rows={data.history.map((x) => ({ key: x.id, cells: [date(x.createdAt), title(x), t(PAY_LABEL[x.method] ?? x.method), x.method === "CASH" ? t("Sur place") : money(x.amount), x.refunded >= x.amount && x.amount > 0 ? <Badge key="s" tone="danger">{t("Remboursé")}</Badge> : x.refunded > 0 ? <Badge key="s" tone="accent">{t("Remboursé {a}", { a: money(x.refunded) })}</Badge> : <Badge key="s" tone="success">{t("Payé")}</Badge>] }))} />
      </section>
      <section className="grid gap-6 xl:grid-cols-2">
        <Card className="h-fit p-6"><p className="font-display text-xl text-ink">{t("Porte-monnaie")}</p><p className="mt-1 text-sm text-muted">{t("Vos remboursements et vos gains d'hôte y arrivent ; vous pouvez aussi l'utiliser pour payer.")}</p><p className="my-4 font-display text-4xl text-ink">{money(data.balance)}</p><Input label={t("Montant en FCFA")} type="number" min="1" value={amount} onChange={(e) => setAmount(e.target.value)} hint={t("Version de démonstration : aucun argent réel ne circule.")} /><div className="mt-4 flex gap-2"><Button loading={busy} disabled={!amount} onClick={() => move("recharge", "Porte-monnaie rechargé")}>{t("Recharger")}</Button><Button variant="outline" loading={busy} disabled={!amount} onClick={() => move("withdraw", "Retrait effectué")}>{t("Retirer")}</Button></div></Card>
        <Card className="p-4 sm:p-6"><p className="mb-3 font-semibold text-ink">{t("Mouvements du porte-monnaie")}</p>{!data.transactions.length && <p className="text-sm text-muted">{t("Aucune transaction")}</p>}<ul>{data.transactions.map((x) => <li key={x.id} className="flex justify-between gap-3 border-b border-line py-2.5 text-sm last:border-0"><span className="text-ink">{t(WALLET_LABEL[x.type])}<span className="block text-xs text-muted">{date(x.createdAt)}</span></span><span className={x.amount > 0 ? "text-emerald-600" : "text-red-600"}>{x.amount > 0 ? "+" : "−"} {money(Math.abs(x.amount))}</span></li>)}</ul></Card>
      </section>
    </div>
  );
}
function Profile() {
  const { t, lang, setLang, dark, setDark, currency, setCurrency } = usePrefs();
  const { user, updateProfile } = useAuth();
  const [f, setF] = useState(user);
  const [pw, setPw] = useState({ current: "", next: "", again: "" });
  const [run, busy] = useAction();
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value });
  return (
    <div className="grid gap-6 xl:grid-cols-2">
      <Card className="p-4 sm:p-6"><form className="grid gap-4" onSubmit={(e) => { e.preventDefault(); const { firstName, lastName, email, phone, city, address, gender, birthDate, bio, interests } = f; run(() => updateProfile({ firstName, lastName, email, phone, city, address, gender, birthDate, bio, interests }), "Profil enregistré"); }}>
        <p className="font-display text-xl text-ink">{t("Mes informations")}</p>
        <div className="flex flex-wrap items-center gap-4">
          <Avatar src={user.avatar} name={user.firstName} size="size-20" className="text-2xl" />
          <div className="grid gap-2">
            <p className="text-sm text-muted">{t("Une photo rassure vos hôtes et les voyageurs que vous accueillez.")}</p>
            <div className="flex flex-wrap gap-2">
              <label className="inline-flex min-h-10 cursor-pointer items-center gap-1.5 rounded-control border border-primary px-3.5 text-sm text-primary hover:bg-primary hover:text-on-primary"><Icon name="image-plus" size={16} />{t(user.avatar ? "Changer la photo" : "Ajouter une photo")}<input type="file" accept="image/jpeg,image/png,image/webp" className="sr-only" onChange={async (e) => { const file = e.target.files[0]; e.target.value = ""; if (file) await run(async () => updateProfile({ avatar: await api.upload(file) }), "Photo enregistrée"); }} /></label>
              {user.avatar && <Button size="sm" variant="ghost" icon="trash" onClick={() => run(() => updateProfile({ avatar: null }), "Photo retirée")}>{t("Retirer")}</Button>}
            </div>
          </div>
        </div>
        <div className="grid gap-4 sm:grid-cols-2"><Input label={t("Prénom")} value={f.firstName} onChange={set("firstName")} required /><Input label={t("Nom")} value={f.lastName} onChange={set("lastName")} required /><Input label={t("E-mail")} type="email" value={f.email} onChange={set("email")} required /><Input label={t("Téléphone")} value={f.phone} onChange={set("phone")} /><Input label={t("Ville")} value={f.city} onChange={set("city")} /><Input label={t("Adresse")} value={f.address} onChange={set("address")} /><Input label={t("Date de naissance")} type="date" value={f.birthDate} onChange={set("birthDate")} /><Select label={t("Sexe")} placeholder="—" value={f.gender} onChange={set("gender")} options={["Homme", "Femme", "Autre"].map((g) => ({ value: g, label: t(g) }))} /></div>
        <Textarea label={t("Quelques mots sur vous")} rows={3} value={f.bio} onChange={set("bio")} />
        <Chips label={t("Centres d'intérêt (pour trouver les hôtes qui vous ressemblent)")} options={[...new Set([...INTERESTS, ...f.interests])]} value={f.interests} onChange={(v) => setF({ ...f, interests: v })} />
        <Button type="submit" loading={busy}>{t("Enregistrer")}</Button>
      </form></Card>
      <div className="grid h-fit min-w-0 gap-6">
        {user.role === "CLIENT" && <Card className="grid gap-4 p-4 sm:p-6"><p className="font-display text-xl text-ink">{t("Vérification d'identité")}</p><IdentityCheck /></Card>}
        <Card className="grid gap-4 p-6"><p className="font-display text-xl text-ink">{t("Préférences")}</p><Select label={t("Langue")} value={lang} onChange={(e) => setLang(e.target.value)} options={[{ value: "fr", label: "Français" }, { value: "en", label: "English" }]} /><Select label={t("Devise")} value={currency} onChange={(e) => setCurrency(e.target.value)} options={["XAF", "EUR", "USD", "NGN", "KES"].map((c) => ({ value: c, label: c }))} /><Select label={t("Apparence")} value={dark ? "1" : "0"} onChange={(e) => setDark(e.target.value === "1")} options={[{ value: "0", label: t("Mode clair") }, { value: "1", label: t("Mode sombre") }]} /></Card>
        <Card className="p-4 sm:p-6"><form className="grid gap-4" onSubmit={async (e) => { e.preventDefault(); if (await run(() => { if (pw.next !== pw.again) throw new Error("Les mots de passe ne correspondent pas"); return api.put("/auth/password", pw); }, "Mot de passe modifié")) setPw({ current: "", next: "", again: "" }); }}><p className="font-display text-xl text-ink">{t("Sécurité")}</p>{[["current", "Ancien mot de passe"], ["next", "Nouveau mot de passe"], ["again", "Confirmer le mot de passe"]].map(([k, l]) => <Input key={k} label={t(l)} type="password" value={pw[k]} onChange={(e) => setPw({ ...pw, [k]: e.target.value })} required />)}<Button type="submit" variant="outline" loading={busy}>{t("Changer mon mot de passe")}</Button></form></Card>
      </div>
    </div>
  );
}
function MyReviews() {
  const { data } = useAsync(() => api.get("/reviews"), "myreviews");
  return data ? <ReviewList reviews={data.reviews} showTarget /> : <Skeleton className="h-32" />;
}
export default function AccountPage() {
  const { user, ready, notifications } = useAuth();
  const { t } = usePrefs();
  const [sp, setSp] = useSearchParams();
  if (!user) return ready ? <Navigate to={`/connexion?next=${encodeURIComponent(`/compte${sp.size ? `?${sp}` : ""}`)}`} replace /> : null;
  const client = user.role === "CLIENT";
  const groups = [
    ["Mes séjours", [client && ["bookings", "Réservations", "calendar"], client && ["favorites", "Favoris", "heart"], client && ["reviews", "Mes avis", "star"]]],
    ["Échanges et argent", [["messages", "Messages", "message", notifications.unreadMessages], client && ["payments", "Paiements", "credit-card"]]],
    ["Compte", [["profile", "Profil et réglages", "settings"]]],
  ];
  const tabs = groups.flatMap(([, i]) => i).filter(Boolean);
  const asked = sp.get("tab") === "wallet" ? "payments" : sp.get("tab");
  const tab = tabs.some(([id]) => id === asked) ? asked : tabs[0][0];
  return (
    <PageShell><Workspace lead={<Avatar src={user.avatar} name={user.firstName} size="size-12" className="text-lg" />} title={t("Bonjour {name}", { name: user.firstName })} subtitle={<span className="flex flex-wrap gap-2">{user.isHost && <Badge tone="success" icon="badge-check">{t("Hôte vérifié")}</Badge>}{user.role === "CLIENT" && user.idStatus === "APPROVED" && !user.isHost && <Badge tone="success" icon="shield">{t("Identité vérifiée")}</Badge>}{(user.kycStatus === "PENDING" || user.idStatus === "PENDING") && <Badge tone="accent">{t("Vérification en cours")}</Badge>}</span>} groups={groups} value={tab} onChange={(id) => setSp({ tab: id })}>
      {tab === "bookings" && <Bookings newId={Number(sp.get("nouvelle")) || undefined} />}{tab === "favorites" && <Favorites />}{tab === "reviews" && <MyReviews />}
      {tab === "messages" && <Inbox key={sp.get("contact")} initial={Number(sp.get("contact")) || undefined} />}{tab === "payments" && <Payments />}{tab === "profile" && <Profile key={user.id} />}
    </Workspace></PageShell>
  );
}
