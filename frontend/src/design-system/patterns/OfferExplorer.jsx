// Recherche et filtres communs. Les filtres sont dans l'adresse de la page.
import { useEffect, useState } from "react";
import { useSearchParams } from "react-router-dom";
import { AMENITIES, FEATURES } from "@shared/price-units.js";
import { addDays, toISODate } from "@shared/format.js";
import { api, query } from "@/services/api";
import { usePrefs } from "@/lib/prefs";
import { useAsync } from "@/hooks/useAsync";
import { useAuth } from "@/hooks/auth";
import { useToast } from "@/design-system/ui/Toast";
import { useRequiredPlatform } from "@/theme/ThemeScope";
import { PLATFORMS, PLATFORM_IDS } from "@/config/platforms";
import { Chips, Input, Select } from "@/design-system/ui/Form";
import { Button } from "@/design-system/ui/Button";
import { Alert, EmptyState } from "@/design-system/ui/primitives";
import { Sheet } from "@/design-system/ui/Menu";
import { OfferGrid } from "./OfferCard";
import { MapView } from "./MapView";

/** Points de la carte. HotelHub : un seul point par hôtel (et non par chambre). */
function pins(items, platform, muted, t) {
  const color = PLATFORMS[platform].theme.primary;
  if (platform === "hotelhub") {
    const hotels = new Map();
    for (const o of items) if (!hotels.has(o.hotelId)) hotels.set(o.hotelId, { ...o, n: items.filter((x) => x.hotelId === o.hotelId).length });
    return [...hotels.values()].map((o) => ({ id: o.hotelId, lat: o.lat, lng: o.lng, label: `${o.host} — ${o.city}`, note: `HotelHub · ${t("{n} chambre(s)", { n: o.n })}`, href: `/hotelhub/hotels/${o.hotelId}`, color, muted }));
  }
  return items.map((o) => ({ id: o.id, lat: o.lat, lng: o.lng, label: `${o.title} — ${o.city}`, note: `${PLATFORMS[platform].name}${o.approx ? ` · ${t("position approximative")}` : ""}`, href: `/${platform}/offres/${o.id}`, approx: o.approx, radius: o.radius, color, muted }));
}

export function OfferExplorer({ mapOnly }) {
  const p = useRequiredPlatform();
  const { t, money, date } = usePrefs();
  const { user } = useAuth();
  const notify = useToast();
  const [sp, setSp] = useSearchParams();
  const f = Object.fromEntries(sp);
  const list = (k) => (f[k] ? f[k].split(",") : []);
  const [q, setQ] = useState(f.q ?? "");
  const [more, setMore] = useState(false);
  const [panel, setPanel] = useState(false);
  const set = (patch) => setSp((prev) => query({ ...Object.fromEntries(prev), page: undefined, ...patch }).slice(1), { replace: true, preventScrollReset: true });
  useEffect(() => { if (q === (f.q ?? "")) return undefined; const id = setTimeout(() => set({ q }), 300); return () => clearTimeout(id); }, [q]);
  const { data, loading, error, reload } = useAsync(() => api.get("/offers", { ...f, platform: p.id, limit: mapOnly ? 100 : 9 }), JSON.stringify([p.id, f, mapOnly, user?.id, user?.interests]));
  // Carte : les logements des autres services sont aussi montrés, en retrait.
  const others = useAsync(() => Promise.all(PLATFORM_IDS.filter((id) => id !== p.id).map((id) => api.get("/offers", { platform: id, limit: 100 }))), `others:${p.id}`, !!mapOnly);
  const facets = data?.facets;
  const opts = (l) => (l ?? []).map((v) => ({ value: v, label: t(v) }));
  const today = toISODate(new Date());
  const sorts = [["", "Pertinence"], ["note", "Mieux notés"], ["populaire", "Plus populaires"], ["recent", "Plus récents"], ...(p.rules.publicPrices ? [["prix-asc", "Prix croissant"], ["prix-desc", "Prix décroissant"]] : []), ...(f.lat ? [["proche", "Plus proches"]] : [])].map(([value, l]) => ({ value, label: t(l) }));
  // La position n'est donnée par le navigateur que sur une adresse sécurisée (https ou localhost).
  const locate = () => {
    if (!window.isSecureContext || !navigator.geolocation) return notify(t("La localisation demande une connexion sécurisée (https)."), "error");
    navigator.geolocation.getCurrentPosition(
      (g) => { set({ lat: g.coords.latitude.toFixed(4), lng: g.coords.longitude.toFixed(4), sort: "proche" }); notify(t("Position trouvée : les logements les plus proches passent en premier.")); },
      (e) => notify(t(e.code === 1 ? "Autorisez l'accès à votre position dans votre navigateur." : e.code === 3 ? "La position met trop de temps à arriver. Réessayez." : "Position indisponible"), "error"),
      { enableHighAccuracy: false, timeout: 10_000, maximumAge: 60_000 },
    );
  };
  const page = Number(f.page ?? 1);
  const labels = { city: t("Ville"), country: t("Pays"), category: t("Type"), from: t("Arrivée"), to: t("Départ"), guests: t("Voyageurs"), minRating: t("Note minimale"), maxPrice: t("Prix maximum par nuit"), amenities: t("Services disponibles"), features: t("Caractéristiques"), lat: t("Autour de moi") };
  const active = Object.keys(labels).filter((k) => f[k]);
  const clear = () => { setQ(""); setSp("", { replace: true, preventScrollReset: true }); };
  const shown = (k) => k === "maxPrice" ? `≤ ${money(Number(f[k]))}` : k === "minRating" ? `≥ ${f[k]} ★` : k === "from" || k === "to" ? `${labels[k]} ${date(f[k])}` : k === "guests" ? `${f[k]}+ ${t("pers.")}` : k === "lat" ? labels.lat : list(k).map((x) => t(x)).join(", ");
  const filters = (
    <div className="grid gap-4">
        <Select label={t("Ville")} placeholder={t("Toutes")} value={f.city ?? ""} onChange={(e) => set({ city: e.target.value })} options={opts(facets?.cities)} />
        {facets?.countries.length > 1 && <Select label={t("Pays")} placeholder={t("Tous")} value={f.country ?? ""} onChange={(e) => set({ country: e.target.value })} options={opts(facets.countries)} />}
        <Select label={t("Type")} placeholder={t("Tous")} value={f.category ?? ""} onChange={(e) => set({ category: e.target.value })} options={opts(facets?.categories)} />
        <div className="grid grid-cols-2 gap-2 lg:grid-cols-1 lg:gap-4">
          <Input label={t("Arrivée")} type="date" min={today} value={f.from ?? ""} onChange={(e) => set({ from: e.target.value, to: e.target.value ? (f.to > e.target.value ? f.to : addDays(e.target.value, 1)) : "" })} />
          <Input label={t("Départ")} type="date" min={f.from ? addDays(f.from, 1) : today} value={f.to ?? ""} onChange={(e) => set({ to: e.target.value })} disabled={!f.from} />
        </div>
        <Select label={t("Voyageurs")} placeholder={t("Indifférent")} value={f.guests ?? ""} onChange={(e) => set({ guests: e.target.value })} options={[1, 2, 3, 4, 6, 8].map((n) => ({ value: String(n), label: `${n}+` }))} />
        <Select label={t("Note minimale")} placeholder={t("Toutes")} value={f.minRating ?? ""} onChange={(e) => set({ minRating: e.target.value })} options={["3", "4", "4.5"].map((n) => ({ value: n, label: `≥ ${n} ★` }))} />
        {p.rules.publicPrices && facets?.maxPrice > 0 && <Select label={t("Prix maximum par nuit")} placeholder={t("Sans limite")} value={f.maxPrice ?? ""} onChange={(e) => set({ maxPrice: e.target.value })} options={[50000, 75000, 100000, 150000].filter((n) => n < facets.maxPrice).map((n) => ({ value: String(n), label: money(n) }))} />}
        <Button variant="ghost" size="sm" icon="filters" onClick={() => setMore(!more)}>{t(p.id === "house-renting" ? "Mes préférences" : "Services disponibles")}</Button>
        {more && <Chips label={p.id === "house-renting" ? t("Services disponibles") : undefined} options={AMENITIES} value={list("amenities")} onChange={(v) => set({ amenities: v })} />}
        {more && p.id === "house-renting" && <Chips label={t("Caractéristiques")} options={FEATURES} value={list("features")} onChange={(v) => set({ features: v })} />}
        <Button variant="outline" size="sm" icon="pin" onClick={locate}>{t("Autour de moi")}</Button>
    </div>
  );
  return (
    <div className="grid gap-8 lg:grid-cols-[270px_minmax(0,1fr)]">
      <aside className="hidden h-fit rounded-card border border-line bg-card p-5 lg:sticky lg:top-24 lg:block lg:max-h-[calc(100vh-7rem)] lg:overflow-y-auto"><p className="mb-4 font-display text-xl text-ink">{t("Filtres")}</p>{filters}</aside>
      <div>
        <div className="sticky top-16 z-20 -mx-4 mb-4 grid gap-3 bg-surface px-4 py-3 sm:mx-0 sm:px-0 lg:static lg:py-0">
          <div className="flex gap-2"><div className="min-w-0 flex-1"><Input aria-label={t("Recherche")} icon="search" value={q} onChange={(e) => setQ(e.target.value)} placeholder={t(p.searchPlaceholder)} /></div><Button variant="outline" icon="filters" className="lg:hidden" onClick={() => setPanel(true)}>{t("Filtres")}{active.length > 0 && ` (${active.length})`}</Button></div>
          <div className="flex items-center justify-between gap-3"><p className="text-sm text-muted" aria-live="polite">{loading && !data ? t("Recherche…") : t("{n} résultat(s)", { n: data?.found ?? 0 })}</p><div className="w-44"><Select aria-label={t("Trier")} value={f.sort ?? ""} onChange={(e) => set({ sort: e.target.value })} options={sorts} /></div></div>
        </div>
        {active.length > 0 && <div className="mb-5 flex flex-wrap gap-2">{active.map((k) => <button key={k} type="button" aria-label={`${t("Retirer le filtre")} ${labels[k]}`} onClick={() => set(k === "from" ? { from: "", to: "" } : k === "lat" ? { lat: "", lng: "", sort: "" } : { [k]: "" })} className="inline-flex min-h-9 items-center gap-1.5 rounded-full border border-line bg-card px-3 text-xs text-ink">{shown(k)}<span aria-hidden>✕</span></button>)}<button type="button" onClick={clear} className="min-h-9 px-2 text-xs font-medium text-primary underline">{t("Tout effacer")}</button></div>}
        <Sheet open={panel} onClose={() => setPanel(false)} title={t("Filtres")} footer={<div className="flex gap-2"><Button variant="ghost" onClick={clear}>{t("Tout effacer")}</Button><Button className="flex-1" onClick={() => setPanel(false)}>{t("Voir {n} résultat(s)", { n: data?.found ?? 0 })}</Button></div>}>{filters}</Sheet>
        {error ? <Alert>{t(error.message)} <button type="button" className="underline" onClick={reload}>{t("Réessayer")}</button></Alert>
          : data?.found === 0 ? <EmptyState title={t("Aucun résultat")} text={t("Essayez d'élargir vos critères de recherche.")} />
          : mapOnly ? <MapView className="h-[72vh] min-h-[480px]" me={f.lat ? { lat: Number(f.lat), lng: Number(f.lng) } : null} points={[...pins(data?.items ?? [], p.id, false, t), ...(others.data ?? []).flatMap((r, i) => pins(r.items, PLATFORM_IDS.filter((id) => id !== p.id)[i], true, t))]} legend={[p.id, ...PLATFORM_IDS.filter((id) => id !== p.id)].map((id) => ({ color: PLATFORMS[id].theme.primary, label: PLATFORMS[id].name, muted: id !== p.id }))} />
          : <OfferGrid offers={data?.items} />}
        {!mapOnly && data?.pages > 1 && (
          <nav aria-label={t("Pages")} className="mt-8 flex items-center justify-center gap-2">
            <Button variant="outline" size="sm" icon="left" disabled={page <= 1} onClick={() => set({ page: page - 1 })}>{t("Précédent")}</Button>
            <span className="px-2 text-sm text-muted">{page} / {data.pages}</span>
            <Button variant="outline" size="sm" iconRight="right" disabled={page >= data.pages} onClick={() => set({ page: page + 1 })}>{t("Suivant")}</Button>
          </nav>
        )}
      </div>
    </div>
  );
}
