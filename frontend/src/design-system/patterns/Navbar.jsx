// Haut de l'écran : une seule ligne, rangée en groupes.
//   Ordinateur : marque · services · pages        réglages · notifications · compte
//   Téléphone  : marque (change de service)        notifications · menu
import { useEffect, useState } from "react";
import { Link, NavLink, useLocation, useNavigate } from "react-router-dom";
import { PLATFORMS, PLATFORM_IDS } from "@/config/platforms";
import { ThemeScope, usePlatform } from "@/theme/ThemeScope";
import { api } from "@/services/api";
import { CURRENCIES, usePrefs } from "@/lib/prefs";
import { useAuth } from "@/hooks/auth";
import { cn } from "@shared/format.js";
import { Button } from "@/design-system/ui/Button";
import { Icon } from "@/design-system/ui/Icon";
import { Dropdown, Segmented, Sheet } from "@/design-system/ui/Menu";
import { useToast } from "@/design-system/ui/Toast";
import { Avatar } from "@/design-system/ui/Avatar";
import { dashboardOf } from "@/lib/safe-redirect";

const row = "flex min-h-11 w-full items-center gap-3 rounded-control px-3 py-2 text-left text-sm text-ink hover:bg-surface-alt";
const Group = ({ title, children }) => <div className="py-2 first:pt-0"><p className="px-3 pb-1 text-xs font-semibold text-muted">{title}</p>{children}</div>;

/** Liens, regroupés une fois pour toutes : mêmes groupes sur toutes les tailles d'écran. */
function useLinks() {
  const platform = usePlatform();
  const { user, isManager, isAdmin } = useAuth();
  const base = platform && `/${platform.id}`;
  const client = user?.role === "CLIENT";
  return {
    base,
    explore: platform
      ? [[`${base}/offres`, "Explorer", "search"], platform.id === "hotelhub" && [`${base}/hotels`, "Hôtels", "hotel"], [`${base}/carte`, "Carte", "map"]].filter(Boolean)
      : [["/destinations", "Destinations", "compass"]],
    infos: platform ? [[`${base}/services`, "Services", "concierge"], [`${base}/a-propos`, "À propos", "file"], [`${base}/contact`, "Contact", "mail"]] : [],
    // Le menu du profil ne répète pas la barre latérale de chaque espace : il mène seulement aux espaces.
    spaces: user ? [isAdmin && ["/admin", "Administration", "shield"], isManager && ["/gestion", "Espace gestion", "settings"], ["/compte", client ? "Mon compte voyageur" : "Messages et profil", "user"], client && !user.isHost && ["/devenir-hote", "Devenir hôte", "house"]].filter(Boolean) : [],
  };
}
function Services() {
  const { t } = usePrefs();
  const current = usePlatform();
  return (
    <>
      <Link to="/" className={cn(row, !current && "bg-surface-alt")}><span className="grid size-9 shrink-0 place-items-center rounded-control bg-surface-alt"><Icon name="grid" /></span><span><span className="block font-semibold">Housing and Hosting</span><span className="block text-xs text-muted">{t("Accueil général")}</span></span></Link>
      {PLATFORM_IDS.map((id) => (
        <Link key={id} to={`/${id}`} aria-current={current?.id === id ? "true" : undefined} className={cn(row, current?.id === id && "bg-surface-alt")}>
          <ThemeScope platform={id}><span className="grid size-9 shrink-0 place-items-center rounded-control bg-primary text-on-primary"><Icon name={PLATFORMS[id].logo} /></span></ThemeScope>
          <span className="min-w-0"><span className="block font-semibold">{PLATFORMS[id].name}</span><span className="block truncate text-xs text-muted">{t(PLATFORMS[id].hero.eyebrow)}</span></span>
          {current?.id === id && <Icon name="check" className="ml-auto text-primary" />}
        </Link>
      ))}
    </>
  );
}
/** Langue, devise et thème, visibles sans ouvrir le menu. */
function SettingsSummary() {
  const { lang, currency, dark } = usePrefs();
  return <><Icon name="globe" size={17} /><span className="text-xs font-semibold">{lang.toUpperCase()}</span><span className="h-4 w-px bg-line" /><span className="text-xs font-semibold">{CURRENCIES.find(([c]) => c === currency)[1]}</span><span className="h-4 w-px bg-line" /><Icon name={dark ? "moon" : "sun"} size={16} /></>;
}
function Settings() {
  const { t, lang, setLang, dark, setDark, currency, setCurrency } = usePrefs();
  return (
    <div className="grid gap-4 p-2">
      <Segmented label={t("Langue")} value={lang} onChange={setLang} options={[["fr", "Français"], ["en", "English"]]} />
      <Segmented label={t("Devise")} value={currency} onChange={setCurrency} options={CURRENCIES} />
      <Segmented label={t("Apparence")} value={dark ? "dark" : "light"} onChange={(v) => setDark(v === "dark")} options={[["light", t("Clair"), "sun"], ["dark", t("Sombre"), "moon"]]} />
    </div>
  );
}
function NotificationList({ close }) {
  const { t, date } = usePrefs();
  const { notifications: n } = useAuth();
  const navigate = useNavigate();
  if (!n.items.length) return <p className="p-4 text-sm text-muted">{t("Aucune notification")}</p>;
  return n.items.map((x) => <button key={x.id} type="button" onClick={() => { close(); if (x.link) navigate(x.link); }} className={cn(row, "items-start")}><span className={cn("mt-1.5 size-2 shrink-0 rounded-full", x.read ? "bg-line" : "bg-primary")} /><span>{t(x.text, x.params)}<span className="block text-xs text-muted">{date(x.createdAt)}</span></span></button>);
}
const Count = ({ n, className }) => n > 0 ? <span className={cn("min-w-4 rounded-full bg-red-600 px-1 text-center text-[10px] leading-4 text-white", className)}>{n > 9 ? "9+" : n}</span> : null;

export function Navbar() {
  const platform = usePlatform();
  const { t } = usePrefs();
  const { user, logout, notifications, loadNotifications } = useAuth();
  const { pathname, search } = useLocation();
  const notify = useToast();
  const links = useLinks();
  const [panel, setPanel] = useState(null);
  useEffect(() => setPanel(null), [pathname, search]);
  // Depuis une page d'accueil, inutile d'y revenir : la connexion mène au tableau de bord.
  const home = pathname === "/" || PLATFORM_IDS.some((id) => pathname === `/${id}`);
  const loginHref = home ? "/connexion" : `/connexion?next=${encodeURIComponent(pathname + search)}`;
  const onLogout = async () => { setPanel(null); await logout(); notify(t("Vous êtes déconnecté de tous les services."), "info"); };
  const seen = () => { if (notifications.unread) api.post("/notifications/read").then(loadNotifications).catch(() => {}); };
  const nav = ({ isActive }) => cn("inline-flex h-10 items-center rounded-control px-3 text-sm whitespace-nowrap", isActive ? "bg-surface-alt font-semibold text-primary" : "text-ink hover:bg-surface-alt");
  const item = ([h, l, i]) => <Link key={h} to={h} className={row}><Icon name={i} className="text-muted" /><span className="flex-1">{t(l)}</span>{h === "/compte" && <Count n={notifications.unreadMessages} />}</Link>;
  const who = user && <div className="flex items-center gap-3 px-3 pb-3"><Avatar src={user.avatar} name={user.firstName} /><span className="min-w-0"><span className="block truncate font-semibold text-ink">{user.firstName} {user.lastName}</span><span className="block truncate text-xs text-muted">{t(user.role === "CLIENT" && user.isHost ? "HOTE" : user.role)}</span></span></div>;
  const bell = <><Icon name="bell" /><Count n={notifications.unread} className="absolute top-1 right-1" /></>;
  const brand = <><span className="grid size-9 shrink-0 place-items-center rounded-control bg-primary text-on-primary"><Icon name={platform?.logo ?? "grid"} /></span><span className="truncate font-display text-base font-semibold sm:text-lg text-ink">{platform?.name ?? "Housing and Hosting"}</span></>;
  return (
    <header className="sticky top-0 z-40 border-b border-line bg-card">
      <div className="mx-auto flex h-16 w-full max-w-7xl items-center gap-1 px-3 sm:px-6 lg:px-8">
        {/* Téléphone et tablette : la marque ouvre le choix du service */}
        <button type="button" aria-label={t("Changer de service")} onClick={() => setPanel("services")} className="flex min-h-11 min-w-0 items-center gap-2.5 rounded-control px-1 lg:hidden">{brand}<Icon name="chevron-down" size={16} className="shrink-0 text-muted" /></button>
        <Link to={links.base ?? "/"} className="mr-2 hidden min-w-0 items-center gap-2.5 lg:flex">{brand}</Link>
        <nav aria-label={t("Navigation principale")} className="hidden items-center gap-0.5 lg:flex">
          <Dropdown button={<>{t("Nos services")}<Icon name="chevron-down" size={14} /></>} panelClass="left-0 w-72"><Services /></Dropdown>
          {links.explore.map(([h, l]) => <NavLink key={h} to={h} end className={nav}>{t(l)}</NavLink>)}
          {links.infos.length > 0 && <Dropdown button={<>{t("En savoir plus")}<Icon name="chevron-down" size={14} /></>} panelClass="left-0 w-52">{links.infos.map(item)}</Dropdown>}
        </nav>
        <div className="ml-auto flex items-center gap-1">
          <div className="hidden lg:block"><Dropdown label={t("Langue, devise et apparence")} buttonClass="gap-1.5 border border-line" button={<SettingsSummary />} panelClass="right-0 w-80"><Settings /></Dropdown></div>
          {user && <div className="hidden lg:block"><Dropdown label={t("Notifications")} buttonClass="relative w-10 justify-center px-0" button={bell} onOpen={seen} panelClass="right-0 max-h-[70vh] w-80 overflow-y-auto">{(close) => <NotificationList close={close} />}</Dropdown></div>}
          <button type="button" aria-label={t("Langue, devise et apparence")} onClick={() => setPanel("settings")} className="hidden h-10 items-center gap-1.5 rounded-control border border-line px-2.5 text-ink sm:inline-flex lg:hidden"><SettingsSummary /></button>
          {user && <button type="button" aria-label={t("Notifications")} onClick={() => { setPanel("notifications"); seen(); }} className="relative grid size-11 place-items-center rounded-full text-ink lg:hidden">{bell}</button>}
          <div className="hidden lg:block">
            {user ? (
              <Dropdown label={t("Mon compte")} buttonClass="rounded-full border border-line py-1 pl-1.5" button={<><span className="relative"><Avatar src={user.avatar} name={user.firstName} size="size-7" className="text-xs" /><Count n={notifications.unreadMessages} className="absolute -top-1.5 -right-2" /></span>{user.firstName}<Icon name="chevron-down" size={14} /></>} panelClass="right-0 w-72 divide-y divide-line">
                <div className="pt-1">{who}</div>
                <div className="py-2">{links.spaces.map(item)}</div>
                <div className="pt-2"><button type="button" onClick={onLogout} className={row}><Icon name="logout" className="text-muted" />{t("Se déconnecter")}</button></div>
              </Dropdown>
            ) : <Button href={loginHref} size="sm" icon="user">{t("Se connecter")}</Button>}
          </div>
          <button type="button" aria-label="Menu" onClick={() => setPanel("menu")} className="grid size-11 place-items-center rounded-full text-ink lg:hidden"><Icon name="menu" size={22} /></button>
        </div>
      </div>
      <Sheet open={panel === "services"} onClose={() => setPanel(null)} title={t("Nos services")}><Services /></Sheet>
      <Sheet open={panel === "settings"} onClose={() => setPanel(null)} title={t("Réglages d'affichage")}><Settings /></Sheet>
      <Sheet open={panel === "notifications"} onClose={() => setPanel(null)} title={t("Notifications")}><NotificationList close={() => setPanel(null)} /></Sheet>
      <Sheet open={panel === "menu"} onClose={() => setPanel(null)} title={user ? t("Bonjour {name}", { name: user.firstName }) : "Menu"} side="right" footer={user ? <Button block variant="outline" icon="logout" onClick={onLogout}>{t("Se déconnecter")}</Button> : <Button block href={loginHref} icon="user">{t("Se connecter")}</Button>}>
        <div className="-mx-3 divide-y divide-line">
          {user && <div className="py-2 first:pt-0">{who}{links.spaces.map(item)}</div>}
          <Group title={platform?.name ?? t("Découvrir")}>{[...links.explore, ...links.infos].map(item)}</Group>
          <Group title={t("Réglages d'affichage")}><Settings /></Group>
        </div>
      </Sheet>
    </header>
  );
}

/** Barre du bas (téléphone et tablette) : les actions les plus utilisées sous le pouce. */
export function BottomNav() {
  const { t } = usePrefs();
  const { user, notifications } = useAuth();
  const { base } = useLinks();
  const { pathname, search } = useLocation();
  const tab = pathname === "/compte" ? new URLSearchParams(search).get("tab") ?? "" : null;
  const space = user && dashboardOf(user);
  const pro = space === "/admin" ? ["/admin", "Admin", "shield", pathname === "/admin"] : space === "/gestion" ? ["/gestion", "Gestion", "settings", pathname.startsWith("/gestion")] : null;
  const items = [
    [base ?? "/", "Accueil", "house", pathname === (base ?? "/")],
    base ? [`${base}/offres`, "Explorer", "search", pathname.startsWith(`${base}/offres`)] : ["/destinations", "Explorer", "search", pathname === "/destinations"],
    pro ?? ["/compte?tab=favorites", "Favoris", "heart", tab === "favorites"],
    ["/compte?tab=messages", "Messages", "message", tab === "messages"],
    user ? ["/compte", "Compte", "user", tab !== null && !["favorites", "messages"].includes(tab)] : ["/connexion", "Compte", "user", pathname === "/connexion"],
  ];
  return (
    <nav aria-label={t("Accès rapide")} className="fixed inset-x-0 bottom-0 z-40 grid grid-cols-5 border-t border-line bg-card pb-[env(safe-area-inset-bottom)] lg:hidden">
      {items.map(([h, l, i, on]) => <Link key={l} to={h} aria-current={on ? "page" : undefined} className={cn("relative flex h-16 flex-col items-center justify-center gap-1 text-[11px]", on ? "font-semibold text-primary" : "text-muted")}><Icon name={i} size={21} />{t(l)}{l === "Messages" && <Count n={notifications.unreadMessages} className="absolute top-2 left-1/2 ml-2" />}</Link>)}
    </nav>
  );
}
