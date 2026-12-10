import { useRequiredPlatform } from "@/theme/ThemeScope";
import { usePrefs } from "@/lib/prefs";
import { OfferExplorer } from "@/design-system/patterns/OfferExplorer";
import { Container } from "@/design-system/ui/primitives";

export default function OffersPage() {
  const p = useRequiredPlatform();
  const { t } = usePrefs();
  return <Container className="py-5 sm:py-10"><h1 className="mb-4 font-display text-2xl sm:mb-8 sm:text-4xl font-semibold text-ink">{t(p.offerNoun.plural)[0].toUpperCase() + t(p.offerNoun.plural).slice(1)}</h1><OfferExplorer /></Container>;
}
export function MapPage() {
  const { t } = usePrefs();
  return <Container className="py-5 sm:py-10"><h1 className="font-display text-2xl sm:text-4xl font-semibold text-ink">{t("Carte")}</h1><p className="mt-2 mb-4 max-w-2xl text-sm text-muted sm:mb-8">{t("Les logements de ce service sont mis en avant ; ceux des autres services restent visibles en plus petit. Pour protéger les hôtes, les maisons et chambres d'hôtes apparaissent dans un cercle : l'adresse exacte est donnée une fois le séjour confirmé.")}</p><OfferExplorer mapOnly /></Container>;
}
