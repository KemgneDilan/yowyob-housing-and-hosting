// Recherche rapide du haut de page : une seule question, « où allez-vous ? ».
// Les dates, voyageurs et autres filtres se choisissent ensuite dans Explorer (inutile de les répéter ici).
import { useId, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { query } from "@/services/api";
import { usePrefs } from "@/lib/prefs";
import { useRequiredPlatform } from "@/theme/ThemeScope";
import { Button } from "@/design-system/ui/Button";
import { Icon } from "@/design-system/ui/Icon";

/** onPhoto : la barre est posée sur une photo sombre (raccourcis en blanc). */
export function SearchBar({ cities, onPhoto = true }) {
  const p = useRequiredPlatform();
  const { t } = usePrefs();
  const navigate = useNavigate();
  const list = useId();
  const [q, setQ] = useState("");
  const go = (v) => { const city = cities.find((c) => c.toLowerCase() === v.trim().toLowerCase()); navigate(`/${p.id}/offres${query(city ? { city } : { q: v.trim() })}`); };
  return (
    <div className="grid gap-3">
      <form role="search" onSubmit={(e) => { e.preventDefault(); go(q); }} className="flex w-full items-center gap-2 rounded-card bg-card p-2 text-left shadow-xl">
        <Icon name="pin" className="ml-2 shrink-0 text-primary" />
        <input aria-label={t("Où allez-vous ?")} list={list} value={q} onChange={(e) => setQ(e.target.value)} placeholder={t("Où allez-vous ? {x}", { x: `(${t(p.searchPlaceholder)})` })} className="h-11 min-w-0 flex-1 bg-transparent px-1 text-sm text-ink placeholder:text-muted focus:outline-none" />
        <datalist id={list}>{cities.map((c) => <option key={c} value={c} />)}</datalist>
        <Button type="submit" icon="search"><span className="hidden sm:inline">{t("Rechercher")}</span></Button>
      </form>
      {cities.length > 0 && (
        <p className="flex flex-wrap items-center gap-2 text-sm">
          {cities.slice(0, 5).map((c) => <button key={c} type="button" onClick={() => go(c)} className={onPhoto ? "rounded-full bg-black/30 px-3 py-1 text-white backdrop-blur hover:bg-black/45" : "rounded-full bg-surface-alt px-3 py-1 text-ink hover:bg-line"}>{c}</button>)}
          <Link to={`/${p.id}/carte`} className={`inline-flex items-center gap-1 rounded-full px-2 py-1 font-semibold underline-offset-2 hover:underline ${onPhoto ? "text-white" : "text-primary"}`}><Icon name="map" size={15} />{t("Voir la carte")}</Link>
        </p>
      )}
    </div>
  );
}
