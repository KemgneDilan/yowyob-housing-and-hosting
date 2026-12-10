import { useState } from "react";
import { Link, Navigate, useLocation, useNavigate, useParams, useSearchParams } from "react-router-dom";
import { useRequiredPlatform } from "@/theme/ThemeScope";
import { api, query } from "@/services/api";
import { usePrefs } from "@/lib/prefs";
import { useAuth } from "@/hooks/auth";
import { useAsync } from "@/hooks/useAsync";
import { useToast } from "@/design-system/ui/Toast";
import { Gallery } from "@/design-system/patterns/Gallery";
import { BookingWidget } from "@/design-system/patterns/BookingWidget";
import { FavoriteButton, OfferCard, OfferFacts, place } from "@/design-system/patterns/OfferCard";
import { ReviewList } from "@/design-system/patterns/Reviews";
import { MapView } from "@/design-system/patterns/MapView";
import { AvailabilityCalendar } from "@/design-system/patterns/AvailabilityCalendar";
import { Avatar } from "@/design-system/ui/Avatar";
import { Alert, Badge, Container, Price, Rating, Skeleton } from "@/design-system/ui/primitives";
import { Button } from "@/design-system/ui/Button";
import { Sheet } from "@/design-system/ui/Menu";
import { Icon } from "@/design-system/ui/Icon";
import { NotFound } from "./NotFoundPage";

export function useShare() {
  const { t } = usePrefs();
  const notify = useToast();
  return async (title) => {
    try {
      if (navigator.share) await navigator.share({ title, url: location.href });
      else { await navigator.clipboard.writeText(location.href); notify(t("Lien copié")); }
    } catch { /* partage annulé */ }
  };
}
/** Petit écran : barre « Réserver » toujours visible, le formulaire s'ouvre dans un panneau. */
function MobileBooking({ label, title, price, children }) {
  const [open, setOpen] = useState(false);
  return (
    <>
      <div className="fixed inset-x-0 bottom-[calc(4rem+env(safe-area-inset-bottom))] z-30 flex items-center justify-between gap-3 border-t border-line bg-card px-4 py-3 lg:hidden">{price}<Button onClick={() => setOpen(true)}>{label}</Button></div>
      <Sheet open={open} onClose={() => setOpen(false)} title={title}>{children}</Sheet>
    </>
  );
}
export const H2 = ({ children }) => <h2 className="mb-3 font-display text-xl text-ink sm:text-2xl">{children}</h2>;

export default function OfferPage() {
  const { id } = useParams();
  const p = useRequiredPlatform();
  const { t, date } = usePrefs();
  const { user, ready, requireAuth } = useAuth();
  const navigate = useNavigate();
  const share = useShare();
  const { pathname, search } = useLocation();
  const [sp] = useSearchParams();
  const dates = { from: sp.get("from"), to: sp.get("to") };
  const { data, error } = useAsync(() => api.get(`/offers/${id}`, dates), `${id}:${user?.id}:${sp}`, !!user);
  const [all, setAll] = useState(false);
  // Le détail d'un logement est réservé aux membres : on revient ici juste après la connexion.
  if (ready && !user) return <Navigate to={`/connexion?next=${encodeURIComponent(pathname + search)}`} replace />;
  const o = data?.offer;
  if (error?.status === 404 || (o && o.platform !== p.id)) return <NotFound />;
  if (error) return <Container className="py-12"><Alert>{t(error.message)}</Alert></Container>;
  if (!o) return <Container className="py-12"><Skeleton className="aspect-[16/7]" /></Container>;
  const { host, hotel, rooms, others, reviews, busy, parent } = data;
  const common = user && host ? host.interests.filter((i) => user.interests.includes(i)) : [];
  const tags = (l) => <ul className="flex flex-wrap gap-2">{l.map((a) => <li key={a} className="flex items-center gap-1.5 rounded-full bg-surface-alt px-3 py-1.5 text-sm text-ink"><Icon name="check" size={14} className="text-primary" />{t(a)}</li>)}</ul>;
  return (
    <Container className="py-4 pb-28 sm:py-8 lg:pb-8">
      <nav aria-label={t("Fil d'Ariane")} className="mb-3 flex gap-1.5 overflow-x-auto text-sm whitespace-nowrap text-muted">
        <Link to={`/${p.id}`}>{p.name}</Link>/<Link to={`/${p.id}/offres`}>{t("Explorer")}</Link>
        {hotel && <>/<Link to={`/hotelhub/hotels/${hotel.id}${query(dates)}`}>{hotel.name}</Link></>}{parent && <>/<Link to={`/${p.id}/offres/${parent.id}`}>{parent.title}</Link></>}
      </nav>
      <header className="mb-4 sm:mb-6">
        <div>
          <div className="mb-2 flex flex-wrap gap-2"><Badge tone="primary">{t(o.category)}</Badge>{o.featured && <Badge tone="accent" icon="sparkles">{t("Coup de cœur")}</Badge>}{p.rules.answerHours > 0 && <Badge tone="success" icon="handshake">{t("Accueil chez l'habitant")}</Badge>}{!o.free && <Badge tone="danger">{t("Indisponible")}</Badge>}</div>
          <h1 className="font-display text-2xl font-semibold text-ink sm:text-4xl lg:text-5xl">{o.title}</h1>
          <p className="mt-2 flex flex-wrap items-center gap-x-4 gap-y-1 text-sm text-muted"><Rating value={o.rating} reviews={o.reviews} /><span className="inline-flex items-center gap-1"><Icon name="pin" size={15} />{place(o)}</span><span className="inline-flex items-center gap-1"><Icon name="user" size={15} />{o.host}</span></p>
        </div>
      </header>
      <div className="grid gap-10 lg:grid-cols-[1fr_380px]">
        <div className="grid min-w-0 gap-8 lg:gap-10">
          <Gallery images={o.images} alt={o.title} actions={<><button type="button" aria-label={t("Partager")} onClick={() => share(o.title)} className="grid size-11 place-items-center rounded-full bg-white/90 text-slate-700 shadow"><Icon name="share" size={18} /></button><FavoriteButton id={o.id} /></>} />
          {o.video && <video src={o.video} controls className="w-full rounded-card" />}
          <section><OfferFacts offer={o} /><p className="mt-5 text-lg leading-relaxed whitespace-pre-line text-ink">{o.description}</p></section>
          {o.amenities.length > 0 && <section><H2>{t("Services disponibles")}</H2>{tags(o.amenities)}</section>}
          {o.features.length > 0 && <section><H2>{t("Les atouts")}</H2>{tags(o.features)}</section>}
          {o.extras.length > 0 && <section><H2>{t(p.extrasTitle)}</H2><ul className="grid gap-4 sm:grid-cols-2">{o.extras.map((x) => <li key={x.title} className="rounded-card border border-line bg-card p-5"><p className="font-semibold text-ink">{x.title}</p><p className="mt-1 text-sm text-muted">{x.description}</p>{x.category && <Badge className="mt-3">{t(x.category)}</Badge>}</li>)}</ul></section>}
          {rooms.length > 0 && <section><H2>{t("Les chambres de la maison")}</H2><ul className="grid gap-4 sm:grid-cols-2">{rooms.map((r) => <li key={r.id}><Link to={`/${p.id}/offres/${r.id}`} className="block overflow-hidden rounded-card border border-line bg-card"><img src={r.images[0]} alt="" className="aspect-video w-full object-cover" /><div className="p-4"><p className="font-semibold text-ink">{r.title}</p><OfferFacts offer={r} /></div></Link></li>)}</ul></section>}
          {o.rules && <section><H2>{t("Règles de la maison")}</H2><p className="text-ink">{o.rules}</p></section>}
          {host && (
            <section className="rounded-card border border-line bg-card p-6">
              <div className="flex flex-wrap items-center gap-4">
                <Avatar src={host.avatar} name={host.name} size="size-16" className="text-xl" />
                <div className="flex-1"><p className="font-display text-xl text-ink">{t("Votre hôte : {name}", { name: host.name })}</p>{host.verified && <p className="flex items-center gap-1 text-sm text-primary"><Icon name="badge-check" size={15} />{t("Identité vérifiée")}</p>}{host.since && <p className="text-xs text-muted">{t("Membre depuis {d}", { d: date(host.since, { month: "long", year: "numeric" }) })}</p>}</div>
                {!o.canEdit && <Button variant="outline" icon="message" onClick={() => requireAuth(() => navigate(`/compte?tab=messages&contact=${host.id}`))}>{t("Écrire à l'hôte")}</Button>}
              </div>
              {host.bio && <p className="mt-4 text-sm text-ink">{host.bio}</p>}
              {common.length > 0 && <p className="mt-3 text-sm text-primary">{t("Vous avez en commun :")} {common.map((c) => t(c)).join(", ")}</p>}
            </section>
          )}
          <section><H2>{t("Disponibilités")}</H2><AvailabilityCalendar busy={busy} units={o.kind === "house" ? Math.max(1, rooms.length) : 1} checkIn={o.checkIn} checkOut={o.checkOut} cleaning={o.cleaning} /></section>
          {o.lat != null && <section><H2>{t("Où se trouve le logement")}</H2>{o.approx && <p className="mb-3 flex items-start gap-2 text-sm text-muted"><Icon name="shield" size={16} className="mt-0.5 shrink-0 text-primary" />{t("Pour protéger votre hôte, le logement se trouve quelque part dans ce cercle. L'adresse exacte vous est donnée dès que votre séjour est confirmé.")}</p>}<MapView className="h-80" points={[{ id: o.id, lat: o.lat, lng: o.lng, label: o.title, approx: o.approx, radius: o.radius }]} /></section>}
          <section><H2>{t("Avis des voyageurs")}</H2><ReviewList reviews={all ? reviews : reviews.slice(0, 4)} />{reviews.length > 4 && !all && <Button className="mt-4" variant="outline" onClick={() => setAll(true)}>{t("Voir tous les avis")}</Button>}</section>
          {others.length > 0 && <section><H2>{t("Autres chambres de l'hôtel")}</H2><div className="grid gap-5 sm:grid-cols-2">{others.slice(0, 4).map((x) => <OfferCard key={x.id} offer={x} />)}</div></section>}
        </div>
        <aside className="hidden h-fit lg:sticky lg:top-24 lg:block"><BookingWidget offer={o} hotel={hotel} host={host} rooms={rooms} initial={dates} />{o.price !== null && p.id !== "hotelhub" && o.canEdit && <p className="mt-3 text-sm text-muted">{t(p.rules.answerHours ? "Votre participation aux charges :" : "Votre tarif :")} <Price amount={o.price} unit={t("nuit")} /></p>}</aside>
      </div>
      <MobileBooking label={t(o.canEdit ? "Gérer" : p.rules.answerHours ? "Faire une demande" : "Réserver")} title={t("Réserver")} price={o.price !== null ? <Price amount={o.price} unit={t("nuit")} /> : <span className="text-sm font-semibold text-ink">{t(p.rules.answerHours ? "Séjourner chez l'habitant" : "Réservez votre séjour")}</span>}><BookingWidget offer={o} hotel={hotel} host={host} rooms={rooms} initial={dates} /></MobileBooking>
    </Container>
  );
}
