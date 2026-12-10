// Pages communes à toute la plateforme (pied de page) : À propos, Contact, Nouveautés, Tendances.
import { useState } from "react";
import { Link } from "react-router-dom";
import { PLATFORMS, PLATFORM_IDS } from "@/config/platforms";
import { api, query } from "@/services/api";
import { usePrefs } from "@/lib/prefs";
import { useAction } from "@/hooks/useAction";
import { useAsync } from "@/hooks/useAsync";
import { ThemeScope } from "@/theme/ThemeScope";
import { PageShell } from "@/design-system/patterns/PageShell";
import { Hero } from "@/design-system/patterns/Hero";
import { FeatureGrid } from "@/design-system/patterns/FeatureGrid";
import { OfferGrid } from "@/design-system/patterns/OfferCard";
import { Alert, Card, Container, Section } from "@/design-system/ui/primitives";
import { Input, Select, Textarea } from "@/design-system/ui/Form";
import { Button } from "@/design-system/ui/Button";
import { Icon } from "@/design-system/ui/Icon";

const PHOTO = (id) => `https://images.unsplash.com/photo-${id}?w=1800&auto=format&fit=crop&q=80`;
const VALUES = [
  { icon: "shield", title: "La confiance d'abord", text: "Identité de chaque voyageur et de chaque hôte vérifiée, adresse exacte donnée seulement après confirmation." },
  { icon: "hand-heart", title: "L'hospitalité camerounaise", text: "Du grand hôtel à la chambre chez l'habitant, l'accueil reste au cœur de chaque séjour." },
  { icon: "user", title: "Un seul compte", text: "Une connexion pour les trois services, vos réservations et vos paiements au même endroit." },
  { icon: "smartphone", title: "Payer comme on paie ici", text: "Orange Money, MTN Mobile Money, carte, porte-monnaie ou espèces selon le service." },
  { icon: "cleaning", title: "Des logements prêts", text: "Un temps de nettoyage est réservé entre deux séjours, réglé par chaque hôte ou hôtel." },
  { icon: "compass", title: "Partout au Cameroun", text: "De Kribi à Maroua, du littoral aux hauts plateaux de l'Ouest." },
];

/** Bandeau d'un service, dans ses propres couleurs. */
function ServiceCard({ id }) {
  const { t } = usePrefs();
  const p = PLATFORMS[id];
  return (
    <ThemeScope platform={id}>
      <Link to={`/${id}`} className="group flex h-full flex-col overflow-hidden rounded-card border border-line bg-card transition hover:-translate-y-0.5 hover:shadow-lg">
        <img src={p.hero.image} alt="" loading="lazy" className="aspect-[16/9] w-full object-cover" />
        <div className="flex flex-1 flex-col gap-2 p-5">
          <p className="flex items-center gap-2 font-display text-2xl text-primary"><span className="grid size-9 place-items-center rounded-control bg-primary text-on-primary"><Icon name={p.logo} size={18} /></span>{p.name}</p>
          <p className="text-xs font-semibold tracking-[0.18em] text-accent uppercase">{t(p.hero.eyebrow)}</p>
          <p className="text-sm text-muted">{t(p.pitch)}</p>
          <span className="mt-auto inline-flex items-center gap-1 pt-2 text-sm font-semibold text-primary">{t("Découvrir")}<Icon name="arrow-right" size={15} className="transition group-hover:translate-x-0.5" /></span>
        </div>
      </Link>
    </ThemeScope>
  );
}

export function HubAboutPage() {
  const { t } = usePrefs();
  const { data } = useAsync(() => api.get("/destinations"), "dest");
  const sum = (k) => data?.destinations.reduce((s, d) => s + d[k], 0);
  const figures = data && [[sum("offers"), "logements"], [sum("hosts"), "hôtes et hôtels"], [data.destinations.length, "villes"], [3, "services, un seul compte"]];
  return (
    <PageShell>
      <Hero variant="banner" eyebrow={t("À propos de Housing and Hosting")} title={t("Se loger au Cameroun, simplement et en confiance")} subtitle={t("Une plateforme qui réunit l'hôtellerie, la location de maisons entières et l'accueil chez l'habitant, avec un seul compte.")} image={PHOTO("1659947234309-804b7fa01cf2")} />
      <Section eyebrow={t("Notre mission")} title={t("Rendre chaque séjour facile à trouver et sûr à réserver")} subtitle={t("Trouver un logement fiable au Cameroun demande souvent du bouche-à-oreille, des appels et de la chance. Nous réunissons au même endroit des hôtels vérifiés, des maisons de particuliers identifiés et des familles qui ouvrent leur porte, avec des paiements adaptés et des règles claires.")}>
        {figures && <div className="grid grid-cols-2 gap-4 lg:grid-cols-4">{figures.map(([n, l]) => <Card key={l} className="p-5 text-center"><p className="font-display text-4xl text-primary">{n}</p><p className="mt-1 text-sm text-muted">{t(l)}</p></Card>)}</div>}
      </Section>
      <Section alt eyebrow={t("Nos services")} title={t("Trois façons de se loger")}><div className="grid gap-6 md:grid-cols-3">{PLATFORM_IDS.map((id) => <ServiceCard key={id} id={id} />)}</div></Section>
      <Section eyebrow={t("Nos engagements")} title={t("Ce qui nous guide")}><FeatureGrid features={VALUES} /></Section>
      <section className="bg-primary py-14 text-on-primary"><div className="mx-auto flex max-w-3xl flex-col items-center px-4 text-center"><h2 className="font-display text-3xl sm:text-4xl">{t("Une question, une idée ?")}</h2><p className="mt-3 opacity-85">{t("Notre équipe lit chaque message.")}</p><div className="mt-7 flex flex-wrap justify-center gap-3"><Button href="/contact" variant="accent" size="lg" icon="mail">{t("Nous écrire")}</Button><Button href="/devenir-hote" variant="light" size="lg">{t("Devenir hôte")}</Button></div></div></section>
    </PageShell>
  );
}

export function HubContactPage() {
  const { t } = usePrefs();
  const [f, setF] = useState({ name: "", email: "", topic: "Une réservation", service: "", message: "" });
  const [run, busy] = useAction();
  const [sent, setSent] = useState(false);
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value });
  const topics = ["Une réservation", "Un paiement ou un remboursement", "Devenir hôte", "La vérification d'identité", "Un problème sur le site", "Autre chose"];
  return (
    <PageShell><Container className="grid gap-10 py-8 sm:py-14 lg:grid-cols-[1fr_1.3fr]">
      <div>
        <p className="mb-3 text-xs font-semibold tracking-[0.18em] text-accent uppercase">{t("Contact")}</p>
        <h1 className="font-display text-3xl leading-tight font-semibold text-ink sm:text-5xl">{t("Écrivez-nous")}</h1>
        <p className="mt-4 text-muted">{t("Une question sur un séjour, un paiement ou votre compte ? Notre équipe vous répond par e-mail, en général sous 48 heures.")}</p>
        <ul className="mt-8 grid gap-4 text-sm text-ink">
          {[["calendar", "Une réservation en cours ?", "Le plus rapide est d'écrire directement à l'hôtel ou à l'hôte depuis « Mes réservations »."], ["credit-card", "Un paiement ?", "Retrouvez paiements en attente, en cours et historique dans l'onglet Paiements de votre compte."], ["shield", "Un souci de sécurité ?", "Signalez-le ici en précisant le numéro de réservation : nous le traitons en priorité."]].map(([i, a, b]) => <li key={a} className="flex gap-3"><span className="grid size-10 shrink-0 place-items-center rounded-control bg-surface-alt text-primary"><Icon name={i} /></span><span><strong className="block">{t(a)}</strong><span className="text-muted">{t(b)}</span></span></li>)}
        </ul>
      </div>
      <Card className="p-5 sm:p-8">
        {sent ? <div className="flex flex-col items-center py-10 text-center"><span className="grid size-14 place-items-center rounded-full bg-surface-alt text-primary"><Icon name="circle-check" size={28} /></span><p className="mt-4 font-display text-2xl text-ink">{t("Message envoyé")}</p><p className="mt-2 text-sm text-muted">{t("Merci ! Nous vous répondrons à l'adresse {e}.", { e: f.email })}</p><Button className="mt-6" variant="outline" onClick={() => { setSent(false); setF({ ...f, message: "" }); }}>{t("Écrire un autre message")}</Button></div> : (
          <form className="grid gap-4" onSubmit={async (e) => { e.preventDefault(); if (await run(() => api.post("/contact", { name: f.name, email: f.email, subject: [t(f.topic), f.service && PLATFORMS[f.service].name].filter(Boolean).join(" · "), message: f.message }))) setSent(true); }}>
            <div className="grid gap-4 sm:grid-cols-2"><Input label={t("Nom")} value={f.name} onChange={set("name")} required /><Input label={t("E-mail")} type="email" value={f.email} onChange={set("email")} required /></div>
            <div className="grid gap-4 sm:grid-cols-2"><Select label={t("Sujet")} value={f.topic} onChange={set("topic")} options={topics.map((x) => ({ value: x, label: t(x) }))} /><Select label={t("Service concerné")} placeholder={t("Plusieurs ou aucun")} value={f.service} onChange={set("service")} options={PLATFORM_IDS.map((id) => ({ value: id, label: PLATFORMS[id].name }))} /></div>
            <Textarea label={t("Message")} rows={6} value={f.message} onChange={set("message")} required />
            <Button type="submit" size="lg" loading={busy} icon="send">{t("Envoyer")}</Button>
          </form>
        )}
      </Card>
    </Container></PageShell>
  );
}

/** Une section par service, chacune dans ses couleurs. */
function PerService({ sort, title, empty }) {
  const { t } = usePrefs();
  const { data, error } = useAsync(() => Promise.all(PLATFORM_IDS.map((id) => api.get("/offers", { platform: id, sort, limit: 3 }))), `hub:${sort}`);
  if (error) return <Section><Alert>{t(error.message)}</Alert></Section>;
  return PLATFORM_IDS.map((id, i) => (
    <ThemeScope key={id} platform={id} as="section" className="border-t border-line bg-surface">
      <Container className="py-10 sm:py-14">
        <div className="mb-6 flex flex-wrap items-end justify-between gap-4">
          <div><p className="mb-2 flex items-center gap-2 text-xs font-semibold tracking-[0.18em] text-accent uppercase"><span className="grid size-7 place-items-center rounded-control bg-primary text-on-primary"><Icon name={PLATFORMS[id].logo} size={14} /></span>{PLATFORMS[id].name}</p><h2 className="font-display text-2xl text-ink sm:text-3xl">{t(title, { what: t(PLATFORMS[id].offerNoun.plural) })}</h2></div>
          <Button variant="outline" href={`/${id}/offres${query({ sort })}`} iconRight="arrow-right">{t("Tout voir")}</Button>
        </div>
        {data?.[i].items.length === 0 ? <p className="text-sm text-muted">{t(empty)}</p> : <OfferGrid offers={data?.[i].items} />}
      </Container>
    </ThemeScope>
  ));
}

export function NewsPage() {
  const { t } = usePrefs();
  return (
    <PageShell>
      <Hero variant="banner" eyebrow={t("Nouveautés")} title={t("Les derniers logements arrivés sur la plateforme")} subtitle={t("Nouveaux hôtels, maisons tout juste publiées, familles qui viennent d'ouvrir leur porte : soyez parmi les premiers à y séjourner.")} image={PHOTO("1615463669098-521a22047a1e")} />
      <PerService sort="recent" title="Nouvelles {what}" empty="Rien de nouveau pour l'instant." />
      <Section alt title={t("Vous avez un logement à proposer ?")} subtitle={t("Une chambre chez vous ou une maison entière : publiez-la, elle apparaîtra ici.")} action={<Button href="/devenir-hote" icon="house">{t("Devenir hôte")}</Button>} />
    </PageShell>
  );
}

export function TrendsPage() {
  const { t } = usePrefs();
  const { data } = useAsync(() => api.get("/destinations"), "dest");
  return (
    <PageShell>
      <Hero variant="banner" eyebrow={t("Tendances")} title={t("Ce que les voyageurs réservent en ce moment")} subtitle={t("Les destinations qui attirent et les logements les plus demandés ces deux derniers mois.")} image={PHOTO("1659947234285-ebf2826cfe15")} />
      <Section eyebrow={t("Destinations du moment")} title={t("Les villes les plus prisées")} action={<Button variant="outline" href="/destinations">{t("Toutes les destinations")}</Button>}>
        <ol className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {data?.destinations.slice(0, 4).map((d, i) => (
            <li key={d.city} className="relative flex h-56 items-end overflow-hidden rounded-card">
              <img src={d.image} alt="" loading="lazy" className="absolute inset-0 h-full w-full object-cover" />
              <div className="absolute inset-0 bg-gradient-to-t from-black/85 to-transparent" />
              <span className="absolute top-3 left-3 grid size-9 place-items-center rounded-full bg-white/90 font-semibold text-slate-900">{i + 1}</span>
              <div className="relative p-4 text-white"><p className="flex items-center gap-1.5 font-display text-2xl"><Icon name="trending" size={18} />{d.city}</p><p className="text-sm">{t("{n} logement(s), {h} hôte(s)", { n: d.offers, h: d.hosts })}</p><p className="mt-2 flex flex-wrap gap-1.5">{d.platforms.map((id) => <Link key={id} to={`/${id}/offres?city=${encodeURIComponent(d.city)}`} className="rounded-full bg-white/25 px-2.5 py-0.5 text-xs hover:bg-white/40">{PLATFORMS[id].name}</Link>)}</p></div>
            </li>
          ))}
        </ol>
      </Section>
      <PerService sort="tendance" title="Les {what} les plus demandées" empty="Pas encore assez de réservations pour dégager une tendance." />
    </PageShell>
  );
}
