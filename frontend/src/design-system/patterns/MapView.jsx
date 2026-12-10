// Carte OpenStreetMap (aucune clé nécessaire).
// - point exact : pastille ; position protégée (approx) : cercle de `radius` mètres.
// - muted : logements des autres services, plus petits et plus pâles.
// - legend : [{ color, label, muted }] ; me : { lat, lng } (« vous êtes ici »).
import { useEffect, useRef } from "react";
import { useNavigate } from "react-router-dom";
import L from "leaflet";
import "leaflet/dist/leaflet.css";
import { usePrefs } from "@/lib/prefs";

/** Boussole fixe : la carte est toujours orientée nord en haut. */
const COMPASS = `<svg viewBox="0 0 64 64" width="52" height="52" aria-hidden="true">
  <circle cx="32" cy="32" r="30" fill="white" stroke="#cbd5e1" stroke-width="2"/>
  <circle cx="32" cy="32" r="24" fill="none" stroke="#e2e8f0" stroke-width="1"/>
  <path d="M32 8 L38 32 L32 29 L26 32 Z" fill="#dc2626"/><path d="M32 56 L26 32 L32 35 L38 32 Z" fill="#475569"/>
  <path d="M8 32 L32 28 L32 36 Z M56 32 L32 36 L32 28 Z" fill="#94a3b8"/>
  <text x="32" y="7" text-anchor="middle" font-size="8" font-weight="700" fill="#dc2626" font-family="sans-serif" dy="0.5">N</text>
</svg>`;

export function MapView({ points, className = "h-72", zoom = 6, onPick, legend, me }) {
  const box = useRef(null);
  const navigate = useNavigate();
  const { t } = usePrefs();
  const cb = useRef(onPick);
  cb.current = onPick;
  const key = JSON.stringify([points.map((p) => [p.id, p.lat, p.lng, p.muted, p.approx]), me]);
  useEffect(() => {
    const theme = (getComputedStyle(box.current).getPropertyValue("--hh-primary") || "#1E2A47").trim();
    const map = L.map(box.current, { scrollWheelZoom: false }).setView([5.5, 11.5], 6);
    L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", { attribution: "© OpenStreetMap", maxZoom: 18 }).addTo(map);
    const compass = L.control({ position: "topright" });
    compass.onAdd = () => { const d = L.DomUtil.create("div"); d.innerHTML = COMPASS; d.title = t("Nord"); d.style.filter = "drop-shadow(0 1px 2px rgba(0,0,0,.25))"; return d; };
    compass.addTo(map);
    L.control.scale({ imperial: false, position: "bottomright" }).addTo(map);
    const list = points.filter((p) => p.lat != null && p.lng != null);
    // Les autres services d'abord, pour que ceux du service courant passent au-dessus.
    for (const p of [...list.filter((x) => x.muted), ...list.filter((x) => !x.muted)]) {
      const color = p.color ?? theme;
      const m = p.approx && !p.muted
        ? L.circle([p.lat, p.lng], { radius: p.radius ?? 600, color, weight: 2, fillColor: color, fillOpacity: 0.22 })
        : L.circleMarker([p.lat, p.lng], p.muted ? { radius: 5, color: "#fff", weight: 1, fillColor: color, fillOpacity: 0.5 } : { radius: 9, color: "#fff", weight: 2, fillColor: color, fillOpacity: 1 });
      m.addTo(map);
      if (p.label) {
        const el = document.createElement("div");
        const a = document.createElement(p.href ? "a" : "span");
        a.textContent = p.label;
        if (p.href) { a.href = p.href; a.onclick = (e) => { e.preventDefault(); navigate(p.href); }; }
        el.append(a);
        if (p.note) { const n = document.createElement("p"); n.textContent = p.note; n.style.cssText = "margin:4px 0 0;font-size:11px;color:#64748b"; el.append(n); }
        m.bindPopup(el);
      }
    }
    if (me) L.circleMarker([me.lat, me.lng], { radius: 8, color: "#fff", weight: 3, fillColor: "#2563eb", fillOpacity: 1 }).addTo(map).bindPopup(t("Vous êtes ici"));
    // Le cadrage suit le service consulté ; les autres services restent visibles autour.
    const focus = [...list.filter((p) => !p.muted), ...(me ? [me] : [])];
    const frame = focus.length ? focus : list;
    if (frame.length === 1) map.setView([frame[0].lat, frame[0].lng], zoom > 6 ? zoom : frame[0].approx ? 14 : 13);
    else if (frame.length) map.fitBounds(frame.map((p) => [p.lat, p.lng]), { padding: [40, 40], maxZoom: 13 });
    map.on("click", (e) => cb.current?.(e.latlng.lat, e.latlng.lng));
    return () => map.remove();
    // La carte est recréée seulement si les points changent.
  }, [key]);
  return (
    <div className="relative">
      <div ref={box} className={`isolate z-0 w-full overflow-hidden rounded-card border border-line ${className}`} />
      {legend?.length > 0 && (
        <ul className="pointer-events-none absolute bottom-3 left-3 z-10 grid gap-1 rounded-control bg-white/95 px-3 py-2 text-xs text-slate-800 shadow-md">
          {legend.map((l) => <li key={l.label} className="flex items-center gap-2"><span className="rounded-full border border-white" style={{ background: l.color, width: l.muted ? 8 : 12, height: l.muted ? 8 : 12, opacity: l.muted ? 0.6 : 1 }} /><span className={l.muted ? "text-slate-500" : "font-semibold"}>{l.label}</span></li>)}
        </ul>
      )}
    </div>
  );
}
