// Administration de toute la plateforme : un seul rôle, avec tous les droits (finances comprises).
import { useState } from "react";
import { Navigate, useSearchParams } from "react-router-dom";
import { PLATFORMS, PLATFORM_IDS } from "@/config/platforms";
import { api } from "@/services/api";
import { usePrefs } from "@/lib/prefs";
import { useAuth } from "@/hooks/auth";
import { useAction } from "@/hooks/useAction";
import { useAsync } from "@/hooks/useAsync";
import { PageShell } from "@/design-system/patterns/PageShell";
import { Workspace } from "@/design-system/patterns/Workspace";
import { ReviewList } from "@/design-system/patterns/Reviews";
import { Button } from "@/design-system/ui/Button";
import { Input, Select } from "@/design-system/ui/Form";
import { useConfirm } from "@/design-system/ui/Confirm";
import { Alert, Badge, Card, EmptyState, Skeleton, Stat, StatusBadge, Table } from "@/design-system/ui/primitives";

function exportCsv(rows, name) {
  // Une cellule commençant par = + - @ serait exécutée par un tableur : on la neutralise.
  const cell = (v) => { const s = String(v ?? ""); return `"${(/^[=+\-@\t\r]/.test(s) ? `'${s}` : s).replace(/"/g, '""')}"`; };
  const url = URL.createObjectURL(new Blob([`﻿${rows.map((r) => r.map(cell).join(",")).join("\n")}`], { type: "text/csv" }));
  const a = document.createElement("a");
  a.href = url; a.download = `${name}.csv`; a.click();
  URL.revokeObjectURL(url);
}
const TX = { PAIEMENT: ["Paiement d'un séjour", "success"], RECHARGE: ["Recharge du porte-monnaie", "neutral"], RETRAIT: ["Retrait du porte-monnaie", "neutral"], GAIN_HOTE: ["Gain versé à l'hôte", "primary"], REMBOURSEMENT: ["Remboursement au voyageur", "danger"], REMBOURSEMENT_CLIENT: ["Reprise sur le gain de l'hôte", "danger"] };
const METHOD = { ORANGE: "Orange Money", MTN: "MTN Mobile Money", CARD: "Carte bancaire", CASH: "Espèces", WALLET: "Porte-monnaie" };

function Settings({ data, reload }) {
  const { t, money } = usePrefs();
  const [f, setF] = useState(data.settings);
  const [run, busy] = useAction();
  const x = data.finance;
  return <div className="grid gap-6"><div className="grid grid-cols-2 gap-2 sm:gap-4 xl:grid-cols-4">{[["Volume payé", money(x.gross)], ["Commission nette", money(x.commission - x.commissionRefunded)], ["Remboursé", money(x.refunded)], ["Paiements", x.payments]].map(([l, v]) => <Stat key={l} icon="chart" label={t(l)} value={v} />)}</div>
    <Card className="max-w-2xl p-4 sm:p-6"><form className="grid gap-4" onSubmit={async (e) => { e.preventDefault(); if (await run(() => api.put("/admin/settings", f), "Réglages enregistrés")) reload(); }}><p className="font-display text-xl text-ink">{t("Réglages")}</p>{[["commission_pct", "Commission (%)"], ["refund_full_days", "Remboursement total si annulé (jours avant)"], ["refund_partial_days", "Remboursement partiel si annulé (jours avant)"], ["refund_partial_pct", "Part remboursée (%)"]].map(([k, l]) => <Input key={k} label={t(l)} type="number" min="0" step="any" value={f[k]} onChange={(e) => setF({ ...f, [k]: e.target.value })} />)}<p className="text-sm font-semibold text-ink">{t("Taux de change (pour 1 FCFA)")}</p><div className="grid grid-cols-2 gap-3">{Object.keys(f.rates).filter((k) => k !== "XAF").map((k) => <Input key={k} label={k} type="number" step="any" min="0" value={f.rates[k]} onChange={(e) => setF({ ...f, rates: { ...f.rates, [k]: e.target.value } })} />)}</div><Button type="submit" loading={busy}>{t("Enregistrer")}</Button></form></Card>
  </div>;
}

/** Pièces envoyées : photos en vignettes, vidéo lisible sur place. */
function Files({ files, video }) {
  const { t } = usePrefs();
  return <div className="flex flex-wrap gap-3">{files.map((f, i) => <a key={f} href={f} target="_blank" rel="noreferrer" title={t("Pièce {n}", { n: i + 1 })}><img src={f} alt={t("Pièce {n}", { n: i + 1 })} className="h-28 w-40 rounded-control border border-line bg-surface-alt object-cover" onError={(e) => { e.currentTarget.replaceWith(Object.assign(document.createElement("span"), { textContent: `PDF ${i + 1}`, className: "grid h-28 w-40 place-items-center rounded-control border border-line text-sm" })); }} /></a>)}{video && <video src={video} controls className="h-28 rounded-control bg-black" />}</div>;
}
const VERIF = { PENDING: ["En attente", "accent"], APPROVED: ["Approuvée", "success"], REJECTED: ["Refusée", "danger"] };

export default function AdminPage() {
  const { user, ready, isAdmin } = useAuth();
  const { t, date, money } = usePrefs();
  const confirm = useConfirm();
  const [sp, setSp] = useSearchParams();
  const [q, setQ] = useState(""), [platform, setPlatform] = useState(""), [kind, setKind] = useState("");
  const { data, error, reload } = useAsync(() => api.get("/admin"), `admin:${user?.id}`, isAdmin);
  const [run, busy] = useAction();
  if (!user) return ready ? <Navigate to="/connexion?next=/admin" replace /> : null;
  if (!isAdmin) return <Navigate to="/" replace />;
  const doIt = async (fn, msg, ask) => { if (ask && !(await confirm({ tone: "danger", ...ask }))) return; if (await run(fn, msg)) reload(); };
  const decide = async (url, msg) => { const ok = await confirm({ tone: "danger", title: "Refuser cette demande ?", confirmLabel: "Refuser", input: { label: "Motif du refus (facultatif)", placeholder: "La personne le verra" } }); if (ok) doIt(() => api.post(url, { approve: false, reason: ok.value || undefined }), msg); };
  const pending = data && data.kyc.filter((k) => k.status === "PENDING").length + data.identity.filter((k) => k.status === "PENDING").length;
  const groups = [
    ["Suivi", [["overview", "Vue d'ensemble", "grid"], ["bookings", "Réservations", "calendar"], ["transactions", "Transactions", "receipt"], ["log", "Historique des actions", "history"], ["contact", "Messages reçus", "mail"]]],
    ["Contrôle", [["kyc", "Vérifications", "shield", pending], ["users", "Utilisateurs", "users"], ["offers", "Annonces", "house"], ["reviews", "Avis", "star"]]],
    ["Plateforme", [["settings", "Finances et réglages", "settings"]]],
  ];
  const tabs = groups.flatMap(([, i]) => i).filter(Boolean);
  const tab = tabs.some(([id]) => id === sp.get("tab")) ? sp.get("tab") : "overview";
  const hit = (s) => String(s ?? "").toLowerCase().includes(q.toLowerCase());
  const btn = (label, fn, variant = "ghost") => <Button key={label} size="sm" variant={variant} disabled={busy} onClick={fn}>{t(label)}</Button>;
  const search = (extra) => <div className="mb-4 grid gap-3 sm:grid-cols-3"><Input aria-label={t("Recherche")} icon="search" placeholder={t("Recherche")} value={q} onChange={(e) => setQ(e.target.value)} />{extra ?? (tab !== "users" && <Select aria-label={t("Service")} placeholder={t("Tous les services")} value={platform} onChange={(e) => setPlatform(e.target.value)} options={PLATFORM_IDS.map((id) => ({ value: id, label: PLATFORMS[id].name }))} />)}</div>;
  const roleOf = (u) => t(u.role === "CLIENT" && u.isHost ? "HOTE" : u.role);
  return (
    <PageShell><Workspace title={t("Administration")} subtitle={t("Tous les droits sur la plateforme, finances comprises")} groups={groups} value={tab} onChange={(id) => { setQ(""); setKind(""); setSp({ tab: id }); }}>
      {error && <Alert>{t(error.message)}</Alert>}
      {!data ? <Skeleton className="h-64" /> : <>
        {tab === "overview" && <div className="grid gap-8">
          <div className="grid grid-cols-2 gap-2 sm:gap-4 xl:grid-cols-4"><Stat icon="users" label={t("Utilisateurs")} value={data.users.length} onClick={() => setSp({ tab: "users" })} /><Stat icon="house" label={t("Annonces")} value={data.offers.length} onClick={() => setSp({ tab: "offers" })} /><Stat icon="shield" label={t("Vérifications en attente")} value={pending} onClick={() => setSp({ tab: "kyc" })} /><Stat icon="wallet" label={t("Volume payé")} value={money(data.finance.gross)} onClick={() => setSp({ tab: "transactions" })} /></div>
          <section><div className="mb-3 flex items-center justify-between gap-3"><h2 className="font-display text-2xl text-ink">{t("Dernières actions")}</h2><Button size="sm" variant="outline" href="/admin?tab=log">{t("Tout l'historique")}</Button></div><Table empty={t("Aucune action")} head={[t("Date"), t("Qui"), t("Action"), t("Cible")]} rows={data.log.slice(0, 8).map((l) => ({ key: l.id, cells: [date(l.createdAt, { day: "numeric", month: "short", hour: "2-digit", minute: "2-digit" }), <span key="w">{l.admin}<span className="block text-xs text-muted">{t(l.role)}</span></span>, t(l.action), l.target] }))} /></section>
        </div>}
        {tab === "users" && <>{search()}<Table empty={t("Aucun résultat")} head={[t("Nom"), t("Contact"), t("Rôle"), t("Identité"), t("Réservations"), t("Actions")]} rows={data.users.filter((u) => hit(`${u.firstName} ${u.lastName} ${u.email}`)).map((u) => ({ key: u.id, actions: true, cells: [`${u.firstName} ${u.lastName}`, <span key="c">{u.email}<br />{u.phone}</span>, <span key="r">{roleOf(u)} {u.suspended && <Badge tone="danger">{t("Suspendu")}</Badge>}</span>, u.role === "CLIENT" ? <Badge key="i" tone={(VERIF[u.idStatus] ?? ["", "neutral"])[1]}>{t(VERIF[u.idStatus]?.[0] ?? "Non envoyée")}</Badge> : "—", data.bookings.filter((b) => b.client.id === u.id).length, u.role === "ADMIN" ? "—" : <div key="a" className="flex flex-wrap gap-1">{btn(u.suspended ? "Réactiver" : "Suspendre", () => doIt(() => api.post(`/admin/users/${u.id}/suspend`, { suspended: !u.suspended }), "Compte modifié", u.suspended ? undefined : { title: "Suspendre ce compte ?", message: `${u.firstName} ${u.lastName}`, confirmLabel: "Suspendre" }))}{u.role !== "PDG" && btn("Supprimer", () => doIt(() => api.del(`/admin/users/${u.id}`), "Compte supprimé", { icon: "trash", title: "Supprimer ce compte ?", message: "Ses réservations seront annulées et remboursées.", confirmLabel: "Supprimer" }))}</div>] }))} /></>}
        {tab === "offers" && <>{search()}<Table empty={t("Aucune annonce")} head={[t("Annonce"), t("Service"), t("Hôtel ou hôte"), t("Statut"), t("Actions")]} rows={data.offers.filter((o) => hit(`${o.title} ${o.city} ${o.host}`) && (!platform || o.platform === platform)).map((o) => ({ key: o.id, actions: true, cells: [<span key="t">{o.title}<span className="block text-xs text-muted">{o.city}</span></span>, PLATFORMS[o.platform].name, o.host, <Badge key="s" tone={o.status === "active" ? "success" : "danger"}>{t({ active: "Disponible", inactive: "Indisponible", disabled: "Désactivée" }[o.status])}</Badge>, <div key="a" className="flex flex-wrap gap-1">{btn(o.status === "disabled" ? "Réactiver" : "Désactiver", () => doIt(() => api.post(`/admin/offers/${o.id}/status`, { disabled: o.status !== "disabled" }), "Statut modifié"))}{btn("Supprimer", () => doIt(() => api.del(`/admin/offers/${o.id}`), "Annonce supprimée", { icon: "trash", title: "Supprimer cette annonce ?", message: "Les réservations seront annulées et remboursées.", confirmLabel: "Supprimer" }))}</div>] }))} /></>}
        {tab === "kyc" && <div className="grid gap-8">
          <section><h2 className="mb-1 font-display text-2xl text-ink">{t("Identité des voyageurs")}</h2><p className="mb-4 text-sm text-muted">{t("Pièce d'identité et vidéo du visage, demandées avant la première réservation.")}</p>
            {data.identity.length ? <div className="grid gap-4">{data.identity.map((k) => <Card key={k.id} className="grid gap-3 p-5 text-sm text-ink"><p className="flex flex-wrap items-center gap-3"><strong>{k.name}</strong><Badge tone={VERIF[k.status][1]}>{t(VERIF[k.status][0])}</Badge><span className="text-muted">{date(k.createdAt)}</span></p><p>{k.email}{k.phone && ` · ${k.phone}`} · {t(k.docType)} {k.docNumber}</p><Files files={k.files} video={k.video} />{k.reason && <p className="text-muted">{t("Motif :")} {t(k.reason)}</p>}{k.status === "PENDING" && <div className="flex gap-2">{btn("Valider l'identité", () => doIt(() => api.post(`/admin/identity/${k.id}`, { approve: true }), "Identité validée"), "primary")}{btn("Refuser", () => decide(`/admin/identity/${k.id}`, "Demande refusée"), "outline")}</div>}</Card>)}</div> : <EmptyState icon="id-card" title={t("Aucune demande")} />}
          </section>
          <section><h2 className="mb-1 font-display text-2xl text-ink">{t("Demandes pour devenir hôte")}</h2><p className="mb-4 text-sm text-muted">{t("Justificatif que le logement est bien à la disposition de l'hôte. Accepter la demande valide aussi son identité.")}</p>
            {data.kyc.length ? <div className="grid gap-4">{data.kyc.map((k) => { const id = data.identity.find((i) => i.userId === k.userId); return <Card key={k.id} className="grid gap-3 p-5 text-sm text-ink"><p className="flex flex-wrap items-center gap-3"><strong>{k.fullName}</strong><Badge tone={VERIF[k.status][1]}>{t(VERIF[k.status][0])}</Badge><span className="text-muted">{date(k.createdAt)}</span></p><p>{k.email} · {k.phone}{k.payProvider && ` · ${k.payProvider} ${k.payAccount}`}</p><p><strong>{t(k.docType)}</strong>{k.docNumber && ` n° ${k.docNumber}`}{k.address && ` · ${k.address}`}</p><Files files={k.files} />{id && <><p className="text-xs font-semibold text-muted uppercase">{t("Identité")} · {t(VERIF[id.status][0])}</p><Files files={id.files} video={id.video} /></>}{k.reason && <p className="text-muted">{t("Motif :")} {t(k.reason)}</p>}{k.status === "PENDING" && <div className="flex gap-2">{btn("Approuver", () => doIt(() => api.post(`/admin/kyc/${k.id}`, { approve: true }), "Hôte approuvé"), "primary")}{btn("Refuser", () => decide(`/admin/kyc/${k.id}`, "Demande refusée"), "outline")}</div>}</Card>; })}</div> : <EmptyState icon="shield" title={t("Aucune demande")} />}
          </section>
        </div>}
        {tab === "reviews" && <ReviewList reviews={data.reviews} showTarget onDelete={(r) => doIt(() => api.del(`/admin/reviews/${r.id}`), "Avis supprimé", { icon: "trash", title: "Supprimer cet avis ?", confirmLabel: "Supprimer" })} />}
        {tab === "bookings" && <>{search()}<Button className="mb-4" variant="outline" size="sm" icon="download" onClick={() => exportCsv([["id", "service", "client", "logement", "debut", "fin", "total", "statut"], ...data.bookings.map((b) => [b.id, b.platform, b.client.name, b.title, b.startDate, b.endDate, b.total ?? "", b.status])], "reservations")}>{t("Exporter en CSV")}</Button><Table empty={t("Aucune réservation")} head={["#", t("Service"), t("Voyageur"), t("Logement"), t("Dates"), t("Montant"), t("Statut")]} rows={data.bookings.filter((b) => hit(`${b.client.name} ${b.title}`) && (!platform || b.platform === platform)).map((b) => ({ key: b.id, cells: [b.id, PLATFORMS[b.platform].name, b.client.name, t(b.title), `${date(b.startDate)} → ${date(b.endDate)}`, !b.total ? t("Gratuit") : money(b.total), <StatusBadge key="s" status={b.status} />] }))} /></>}
        {tab === "transactions" && (() => {
          const list = data.transactions.filter((x) => hit(`${x.person} ${x.title ?? ""} ${x.bookingId ?? ""}`) && (!kind || x.type === kind));
          return <>{search(<Select aria-label={t("Type")} placeholder={t("Tous les types")} value={kind} onChange={(e) => setKind(e.target.value)} options={Object.entries(TX).map(([value, [l]]) => ({ value, label: t(l) }))} />)}
            <div className="mb-4 flex flex-wrap items-center gap-3"><Button variant="outline" size="sm" icon="download" onClick={() => exportCsv([["date", "type", "personne", "service", "sejour", "reservation", "moyen", "montant", "commission", "rembourse"], ...list.map((x) => [x.createdAt, x.type, x.person, x.platform ?? "", x.title ?? "", x.bookingId ?? "", x.method ?? "", x.amount, x.commission, x.refunded])], "transactions")}>{t("Exporter en CSV")}</Button><span className="text-sm text-muted">{t("{n} opération(s)", { n: list.length })}</span></div>
            <Table empty={t("Aucune transaction")} head={[t("Date"), t("Opération"), t("Personne"), t("Séjour"), t("Moyen"), t("Montant")]} rows={list.map((x) => ({ key: x.id, cells: [date(x.createdAt, { day: "numeric", month: "short", year: "numeric", hour: "2-digit", minute: "2-digit" }), <Badge key="k" tone={TX[x.type]?.[1] ?? "neutral"}>{t(TX[x.type]?.[0] ?? x.type)}</Badge>, x.person, x.title ? <span key="s">{t(x.title)}<span className="block text-xs text-muted">{x.platform && PLATFORMS[x.platform].name} · #{x.bookingId}</span></span> : "—", x.method ? t(METHOD[x.method] ?? x.method) : "—", <span key="m" className={x.amount < 0 ? "text-red-600" : ""}>{x.method === "CASH" ? t("Sur place") : money(x.amount)}{x.commission > 0 && <span className="block text-xs text-muted">{t("Commission")} {money(x.commission)}</span>}{x.refunded > 0 && <span className="block text-xs text-red-600">{t("Remboursé {a}", { a: money(x.refunded) })}</span>}</span>] }))} />
          </>;
        })()}
        {tab === "contact" && <Table empty={t("Aucun message")} head={[t("Date"), t("Nom"), t("Sujet"), t("Message")]} rows={data.contact.map((c) => ({ key: c.id, cells: [date(c.createdAt), <span key="n">{c.name}<br />{c.email}</span>, c.subject, c.message] }))} />}
        {tab === "log" && (() => {
          const roles = [...new Set(data.log.map((l) => l.role))];
          const list = data.log.filter((l) => hit(`${l.admin} ${l.action} ${l.target} ${l.details}`) && (!kind || l.role === kind));
          return <>{search(<Select aria-label={t("Rôle")} placeholder={t("Tous les comptes")} value={kind} onChange={(e) => setKind(e.target.value)} options={roles.map((r) => ({ value: r, label: t(r) }))} />)}
            <div className="mb-4 flex flex-wrap items-center gap-3"><Button variant="outline" size="sm" icon="download" onClick={() => exportCsv([["date", "qui", "role", "action", "cible", "details"], ...list.map((l) => [l.createdAt, l.admin, l.role, l.action, l.target, l.details])], "historique")}>{t("Exporter en CSV")}</Button><span className="text-sm text-muted">{t("Toutes les actions de la plateforme : voyageurs, hôtes, équipes d'hôtel et administration.")}</span></div>
            <Table empty={t("Aucune action")} head={[t("Date"), t("Qui"), t("Action"), t("Cible"), t("Détails")]} rows={list.map((l) => ({ key: l.id, cells: [date(l.createdAt, { day: "numeric", month: "short", year: "numeric", hour: "2-digit", minute: "2-digit" }), <span key="w">{l.admin}<span className="block text-xs text-muted">{t(l.role)}</span></span>, t(l.action), l.target, l.details] }))} />
          </>;
        })()}
        {tab === "settings" && <Settings data={data} reload={reload} />}
      </>}
    </Workspace></PageShell>
  );
}
