import { Link } from "react-router-dom";
import { useRequiredPlatform } from "@/theme/ThemeScope";
import { api, query } from "@/services/api";
import { usePrefs } from "@/lib/prefs";
import { useAsync } from "@/hooks/useAsync";
import { Hero } from "@/design-system/patterns/Hero";
import { SearchBar } from "@/design-system/patterns/SearchBar";
import { OfferGrid } from "@/design-system/patterns/OfferCard";
import { HotelCard } from "@/design-system/patterns/HotelCard";
import { FeatureGrid } from "@/design-system/patterns/FeatureGrid";
import { OtherPlatforms } from "@/design-system/patterns/OtherPlatforms";
import { Button } from "@/design-system/ui/Button";
import { Avatar } from "@/design-system/ui/Avatar";
import { Icon } from "@/design-system/ui/Icon";
import { Alert, Rating, Section, Stars } from "@/design-system/ui/primitives";
import { TESTIMONIALS } from "@/config/content";

/** Étapes du service, numérotées. */
function Steps({ steps }) {
  const { t } = usePrefs();
  return (
    <ol className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
      {steps.map((s, i) => (
        <li key={s.title} className="relative rounded-card border border-line bg-card p-5">
          <span className="absolute top-4 right-5 font-display text-4xl text-line">{i + 1}</span>
          <span className="mb-4 grid size-11 place-items-center rounded-control bg-primary text-on-primary"><Icon name={s.icon} size={20} /></span>
          <p className="font-semibold text-ink">{t(s.title)}</p>
          <p className="mt-1 text-sm text-muted">{t(s.text)}</p>
        </li>
      ))}
    </ol>
  );
}

/** Portraits des hôtes : la rencontre passe avant le logement. */
function Hosts({ platform }) {
  const { t } = usePrefs();
  const { data } = useAsync(() => api.get("/hosts", { platform }), `hosts:${platform}`);
  if (!data?.hosts.length) return null;
  return (
    <Section eyebrow={t("Vos hôtes")} title={t("Des familles qui ont envie de vous rencontrer")} subtitle={t("Chaque hôte a fait vérifier son identité et son logement. Choisissez celui qui vous ressemble.")}>
      <ul className="grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
        {data.hosts.slice(0, 8).map((h) => (
          <li key={h.id}>
            <Link to={`/${platform}/offres/${h.offer}`} className="flex h-full flex-col items-center rounded-card border border-line bg-card p-5 text-center transition hover:-translate-y-0.5 hover:shadow-lg">
              <Avatar src={h.avatar} name={h.name} size="size-20" className="text-2xl ring-4 ring-surface-alt" />
              <p className="mt-3 font-display text-xl text-ink">{h.name}</p>
              <p className="flex items-center gap-1 text-sm text-muted"><Icon name="pin" size={14} />{h.city}</p>
              {h.rating > 0 && <p className="mt-1"><Rating value={h.rating} reviews={h.reviews} /></p>}
              {h.bio && <p className="mt-3 line-clamp-3 text-sm text-ink">« {h.bio} »</p>}
              {h.interests.length > 0 && <p className="mt-3 flex flex-wrap justify-center gap-1.5">{h.interests.slice(0, 3).map((i) => <span key={i} className="rounded-full bg-surface-alt px-2.5 py-0.5 text-xs text-ink">{t(i)}</span>)}</p>}
            </Link>
          </li>
        ))}
      </ul>
    </Section>
  );
}

function Testimonials({ items }) {
  const { t } = usePrefs();
  return (
    <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
      {items.map((x) => (
        <figure key={x.name} className="flex flex-col rounded-card border border-line bg-card p-5">
          <div className="flex items-center justify-between"><Stars count={x.rating} /><Icon name="quote" size={22} className="text-line" /></div>
          <blockquote className="mt-3 flex-1 text-sm leading-relaxed text-ink">{t(x.text)}</blockquote>
          <figcaption className="mt-5 flex items-center gap-3 border-t border-line pt-4">
            <img src={x.photo} alt="" loading="lazy" className="size-12 shrink-0 rounded-full object-cover" />
            <span className="min-w-0 text-sm"><span className="block font-semibold text-ink">{x.name}</span><span className="block text-xs text-muted">{t(x.who)} · {x.city}</span><span className="block text-xs text-muted">{t(x.when)}</span></span>
          </figcaption>
        </figure>
      ))}
    </div>
  );
}

export default function PlatformHomePage() {
  const p = useRequiredPlatform();
  const { t } = usePrefs();
  const { data, error } = useAsync(() => Promise.all([api.get("/offers", { platform: p.id, limit: 100 }), p.id === "hotelhub" ? api.get("/hotels") : null]), p.id);
  const [offers, hotels] = data ?? [];
  const top = offers && [...offers.items].sort((a, b) => b.featured - a.featured || b.rating - a.rating);
  const stories = offers?.items.filter((o) => o.extras.length).slice(0, 3) ?? [];
  const regions = offers ? [...offers.facets.cities].map((c) => [c, offers.items.filter((o) => o.city === c)]).sort((a, b) => b[1].length - a[1].length).slice(0, 8) : [];
  return (
    <>
      <Hero variant={p.hero.variant} eyebrow={t(p.hero.eyebrow)} title={t(p.hero.title)} subtitle={t(p.hero.subtitle)} image={p.hero.image}><SearchBar cities={offers?.facets.cities ?? []} onPhoto={p.hero.variant !== "split"} /></Hero>
      <Section eyebrow={t("Comment ça se passe")} title={t("En quatre étapes")}><Steps steps={p.steps} /></Section>
      {p.showHosts && <Hosts platform={p.id} />}
      <Section alt eyebrow={t("Pourquoi {name}", { name: p.name })} title={t(p.tagline)} subtitle={t(p.pitch)}><FeatureGrid features={p.features} /></Section>
      {error && <Section><Alert>{t(error.message)}</Alert></Section>}
      {hotels && <Section eyebrow={t("Nos hôtels")} title={t("Les hôtels les mieux notés")} action={<Button href="/hotelhub/hotels" variant="outline">{t("Tous les hôtels")}</Button>}><div className="grid gap-6 sm:grid-cols-2 lg:grid-cols-3">{hotels.hotels.slice(0, 3).map((h) => <HotelCard key={h.id} hotel={h} />)}</div></Section>}
      <Section eyebrow={t("Sélection")} title={t("Nos coups de cœur")} action={<Button href={`/${p.id}/offres`} variant="outline" iconRight="arrow-right">{t("Tout voir")}</Button>}><OfferGrid offers={top?.slice(0, 6)} /></Section>
      {p.showHosts && stories.length > 0 && (
        <Section alt eyebrow={t("Expériences")} title={t("Ce que vos hôtes partagent avec vous")} subtitle={t("Des moments proposés par les familles qui vous accueillent : on ne les achète pas, on les vit avec eux.")}>
          <div className="grid gap-6 md:grid-cols-3">{stories.map((o) => <Link key={o.id} to={`/${p.id}/offres/${o.id}`} className="group overflow-hidden rounded-card border border-line bg-card"><div className="overflow-hidden"><img src={o.images[0]} alt="" loading="lazy" className="aspect-video w-full object-cover transition duration-500 group-hover:scale-105" /></div><div className="p-5"><p className="text-xs font-semibold tracking-wide text-accent uppercase">{t(o.extras[0].category ?? "Partage")}</p><p className="mt-1 font-display text-xl text-ink">{o.extras[0].title}</p><p className="mt-1 text-sm text-muted">{o.extras[0].description}</p><p className="mt-3 flex items-center gap-1 text-xs text-ink"><Icon name="user" size={13} />{t("avec {name}", { name: o.host })} · {o.city}</p></div></Link>)}</div>
        </Section>
      )}
      {p.showHosts && regions.length > 2 && (
        <Section eyebrow={t("Partout au Cameroun")} title={t("Du littoral au Grand Nord")}>
          <ul className="grid grid-cols-2 gap-3 sm:grid-cols-4">{regions.map(([city, list]) => <li key={city}><Link to={`/${p.id}/offres${query({ city })}`} className="group relative flex h-36 items-end overflow-hidden rounded-card"><img src={list[0].images[0]} alt="" loading="lazy" className="absolute inset-0 h-full w-full object-cover transition duration-500 group-hover:scale-105" /><span className="absolute inset-0 bg-gradient-to-t from-black/80 to-transparent" /><span className="relative p-4 text-white"><span className="block font-display text-xl">{city}</span><span className="text-xs">{t("{n} hôte(s)", { n: new Set(list.map((o) => o.host)).size })}</span></span></Link></li>)}</ul>
        </Section>
      )}
      <Section alt eyebrow={t("Témoignages")} title={t("Ils racontent leur séjour")}><Testimonials items={TESTIMONIALS[p.id]} /></Section>
      {p.showHosts && (
        <section className="bg-primary py-14 text-on-primary"><div className="mx-auto flex max-w-3xl flex-col items-center px-4 text-center"><h2 className="font-display text-3xl sm:text-4xl">{t("Vous aussi, ouvrez votre porte")}</h2><p className="mt-3 opacity-85">{t("Accueillez des voyageurs chez vous, partagez votre culture et couvrez une partie de vos charges.")}</p><Button className="mt-7" href="/devenir-hote" variant="accent" size="lg" icon="house">{t("Devenir hôte")}</Button></div></section>
      )}
      <OtherPlatforms current={p.id} />
    </>
  );
}
