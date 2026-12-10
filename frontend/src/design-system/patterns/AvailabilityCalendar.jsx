// Calendrier de disponibilité d'un logement : jours libres, occupés, et heure à laquelle
// le logement redevient libre (départ du voyageur précédent + temps de nettoyage).
import { useState } from "react";
import { cn, toISODate } from "@shared/format.js";
import { usePrefs } from "@/lib/prefs";
import { Icon } from "@/design-system/ui/Icon";

/** État d'un jour. units : nombre de chambres (maison d'hôtes) ou 1. */
function dayState(day, busy, units) {
  const inside = new Set(), leaving = [], arriving = [];
  for (const b of busy) {
    if (b.from < day && day < b.to) inside.add(b.unit);
    else if (b.to === day) leaving.push(b);
    else if (b.from === day) arriving.push(b);
  }
  const blocked = new Set([...inside, ...leaving.filter((b) => arriving.some((a) => a.unit === b.unit)).map((b) => b.unit)]);
  if (blocked.size >= units) return { kind: "busy" };
  if (units > 1 && (inside.size || leaving.length || arriving.length)) return { kind: "partial" };
  if (leaving.length) { const b = leaving.at(-1); return { kind: "after", time: b.freeAt, nextDay: b.freeDay }; }
  if (arriving.length) return { kind: "before", time: arriving[0].arrival };
  return { kind: "free" };
}

export function AvailabilityCalendar({ busy, units = 1, checkIn, checkOut, cleaning }) {
  const { t, locale } = usePrefs();
  const today = toISODate(new Date());
  const [m, setM] = useState(() => { const d = new Date(); return new Date(d.getFullYear(), d.getMonth(), 1); });
  const first = (m.getDay() + 6) % 7; // lundi en premier
  const days = new Date(m.getFullYear(), m.getMonth() + 1, 0).getDate();
  const iso = (d) => toISODate(new Date(m.getFullYear(), m.getMonth(), d));
  const weekdays = Array.from({ length: 7 }, (_, i) => new Date(2024, 0, 1 + i).toLocaleDateString(locale, { weekday: "narrow" }));
  const style = {
    free: "bg-emerald-50 text-emerald-900 ring-1 ring-emerald-200 dark:bg-emerald-500/10 dark:text-emerald-200 dark:ring-emerald-500/30",
    busy: "bg-surface-alt text-muted line-through",
    partial: "bg-amber-50 text-amber-900 ring-1 ring-amber-200 dark:bg-amber-500/10 dark:text-amber-200",
    after: "bg-[linear-gradient(135deg,var(--hh-surface-alt)_50%,#d1fae5_50%)] text-ink ring-1 ring-emerald-200",
    before: "bg-[linear-gradient(135deg,#d1fae5_50%,var(--hh-surface-alt)_50%)] text-ink ring-1 ring-emerald-200",
    past: "text-muted/50",
  };
  const label = (s) => ({ free: t("Libre"), busy: t("Occupé"), partial: t("Certaines chambres sont prises"), after: t("Libre à partir de {h}", { h: s.time }), before: t("Libre jusqu'à {h}", { h: s.time }) })[s.kind];
  const prev = new Date(m.getFullYear(), m.getMonth() - 1, 1);
  return (
    <div className="rounded-card border border-line bg-card p-4 sm:p-6">
      <div className="mb-4 flex items-center justify-between gap-3">
        <button type="button" aria-label={t("Mois précédent")} disabled={toISODate(new Date(m.getFullYear(), m.getMonth(), 0)) < today} onClick={() => setM(prev)} className="grid size-10 place-items-center rounded-full text-ink hover:bg-surface-alt disabled:opacity-30"><Icon name="left" /></button>
        <p className="font-display text-xl text-ink capitalize">{m.toLocaleDateString(locale, { month: "long", year: "numeric" })}</p>
        <button type="button" aria-label={t("Mois suivant")} onClick={() => setM(new Date(m.getFullYear(), m.getMonth() + 1, 1))} className="grid size-10 place-items-center rounded-full text-ink hover:bg-surface-alt"><Icon name="right" /></button>
      </div>
      <div className="grid grid-cols-7 gap-1 text-center text-xs sm:gap-1.5">
        {weekdays.map((w, i) => <span key={i} className="pb-1 font-semibold text-muted uppercase">{w}</span>)}
        {Array.from({ length: first }, (_, i) => <span key={`e${i}`} />)}
        {Array.from({ length: days }, (_, i) => {
          const d = iso(i + 1), past = d < today, s = past ? { kind: "past" } : dayState(d, busy, units);
          return (
            <span key={d} title={past ? undefined : label(s)} aria-label={`${d} : ${past ? t("passé") : label(s)}`} className={cn("relative flex aspect-square flex-col items-center justify-center rounded-control text-sm", style[s.kind], d === today && "font-bold")}>
              {i + 1}
              {(s.kind === "after" || s.kind === "before") && <span className="text-[9px] leading-none font-semibold no-underline sm:text-[10px]">{s.kind === "after" ? "≥" : "<"}{s.time}</span>}
            </span>
          );
        })}
      </div>
      <ul className="mt-4 flex flex-wrap gap-x-4 gap-y-2 text-xs text-muted">
        {[["free", "Libre"], ["busy", "Occupé"], ["after", "Libre à partir de l'heure indiquée"], ...(units > 1 ? [["partial", "Certaines chambres sont prises"]] : [])].map(([k, l]) => <li key={k} className="flex items-center gap-1.5"><span className={cn("size-4 rounded", style[k])} />{t(l)}</li>)}
      </ul>
      <p className="mt-3 flex items-start gap-2 border-t border-line pt-3 text-xs text-muted"><Icon name="cleaning" size={15} className="mt-0.5 shrink-0 text-primary" />{t("Arrivée dès {a}, départ avant {b}. Après chaque départ, {n} min sont réservées au nettoyage avant l'arrivée suivante.", { a: checkIn, b: checkOut, n: cleaning })}</p>
    </div>
  );
}
