// Devenir hôte : identité (pièce + vidéo du visage) et preuve que le logement est à sa disposition.
import { useState } from "react";
import { Navigate } from "react-router-dom";
import { api } from "@/services/api";
import { usePrefs } from "@/lib/prefs";
import { useAuth } from "@/hooks/auth";
import { useAction } from "@/hooks/useAction";
import { useAsync } from "@/hooks/useAsync";
import { PageShell } from "@/design-system/patterns/PageShell";
import { FeatureGrid } from "@/design-system/patterns/FeatureGrid";
import { IdentityFields, emptyIdentity, identityReady } from "@/design-system/patterns/Identity";
import { FileInput, Input, Select } from "@/design-system/ui/Form";
import { Alert, Card, Container, EmptyState } from "@/design-system/ui/primitives";
import { Button } from "@/design-system/ui/Button";
import { Icon } from "@/design-system/ui/Icon";

const WHY = [{ icon: "shield", title: "Confiance", text: "Un profil vérifié rassure les voyageurs." }, { icon: "users", title: "Rencontres", text: "Accueillez des voyageurs du monde entier." }, { icon: "wallet", title: "Un seul dossier", text: "Une vérification suffit pour House Renting et Room Renting." }];
const PROOFS = ["Titre foncier", "Contrat de bail (avec accord du propriétaire pour sous-louer)", "Attestation de propriété ou de jouissance", "Facture récente ENEO ou CAMWATER au nom de l'hôte"];
const Step = ({ n, title, text, children }) => (
  <Card className="grid gap-5 p-4 sm:p-6">
    <div className="flex items-start gap-3"><span className="grid size-9 shrink-0 place-items-center rounded-full bg-primary font-semibold text-on-primary">{n}</span><div><p className="font-display text-xl text-ink">{title}</p>{text && <p className="text-sm text-muted">{text}</p>}</div></div>
    {children}
  </Card>
);

export default function BecomeHostPage() {
  const { user, ready, refresh } = useAuth();
  const { t, date } = usePrefs();
  const { data, reload } = useAsync(() => api.get("/kyc"), `kyc:${user?.id}:${user?.kycStatus}`, !!user);
  const [f, setF] = useState({ fullName: user ? `${user.firstName} ${user.lastName}` : "", phone: user?.phone ?? "", propertyType: PROOFS[0], propertyReference: "", propertyAddress: "", propertyFiles: [], payProvider: "", payAccount: "", accept: false });
  const [identity, setIdentity] = useState(emptyIdentity);
  const [run, busy] = useAction();
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value });
  if (!user) return ready ? <Navigate to="/connexion?next=/devenir-hote" replace /> : null;
  const r = data?.request;
  const needId = !["APPROVED", "PENDING"].includes(user.idStatus);
  const complete = f.accept && f.propertyFiles.length > 0 && f.propertyAddress.trim() && (!needId || identityReady(identity));
  return (
    <PageShell><Container className="max-w-4xl py-5 sm:py-10">
      <h1 className="mb-2 font-display text-2xl font-semibold text-ink sm:text-4xl">{t("Devenir hôte")}</h1>
      <p className="mb-6 max-w-2xl text-muted sm:mb-8">{t("Pour protéger les voyageurs, nous vérifions votre identité et nous nous assurons que le logement est bien à votre disposition. Comptez en général une journée.")}</p>
      {user.isHost ? <EmptyState icon="badge-check" title={t("Vous êtes hôte !")} text={t("Vous pouvez publier vos logements.")} action={<Button href="/gestion">{t("Espace gestion")}</Button>} />
        : user.role !== "CLIENT" ? <Alert tone="info">{t("Seuls les comptes voyageurs peuvent devenir hôtes")}</Alert>
        : r?.status === "PENDING" ? <EmptyState icon="hourglass" title={t("Demande en cours d'examen")} text={t("Envoyée le {d}. Vous recevrez une notification.", { d: date(r.createdAt) })} action={<Button variant="outline" onClick={() => { refresh(); reload(); }}>{t("Actualiser")}</Button>} />
        : (
          <div className="grid gap-8">
            {r?.status === "REJECTED" && <Alert>{t("Demande refusée.")} {t(r.reason)} {t("Vous pouvez envoyer une nouvelle demande.")}</Alert>}
            <FeatureGrid features={WHY} />
            <form className="grid gap-6" onSubmit={async (e) => { e.preventDefault(); if (await run(() => api.post("/kyc", { ...f, ...(needId && { identity }) }), "Demande envoyée")) { await refresh(); reload(); } }}>
              <Step n={1} title={t("Vous")}>
                <div className="grid gap-4 sm:grid-cols-2"><Input label={t("Nom complet")} value={f.fullName} onChange={set("fullName")} required /><Input label={t("Téléphone")} type="tel" value={f.phone} onChange={set("phone")} required /><Select label={t("Compte pour recevoir vos gains")} placeholder={t("Aucun pour l'instant")} value={f.payProvider} onChange={set("payProvider")} options={["Orange Money", "MTN Mobile Money"].map((v) => ({ value: v, label: v }))} />{f.payProvider && <Input label={t("Numéro du compte")} value={f.payAccount} onChange={set("payAccount")} required />}</div>
              </Step>
              <Step n={2} title={t("Votre identité")} text={needId ? t("Pièce d'identité et courte vidéo de votre visage. Elles ne sont vues que par l'équipe de vérification.") : undefined}>
                {needId ? <IdentityFields value={identity} onChange={setIdentity} /> : <p className="flex items-center gap-2 text-sm text-ink"><Icon name={user.idStatus === "APPROVED" ? "badge-check" : "hourglass"} className="text-primary" />{t(user.idStatus === "APPROVED" ? "Identité déjà vérifiée : rien à refaire." : "Identité déjà envoyée, en cours de vérification.")}</p>}
              </Step>
              <Step n={3} title={t("Votre logement")} text={t("Un justificatif montrant que vous pouvez accueillir des voyageurs dans ce logement.")}>
                <div className="grid gap-4 sm:grid-cols-2"><Select label={t("Type de justificatif")} value={f.propertyType} onChange={set("propertyType")} options={PROOFS.map((p) => ({ value: p, label: t(p) }))} /><Input label={t("Référence (facultatif)")} value={f.propertyReference} onChange={set("propertyReference")} hint={t("N° du titre foncier, du contrat ou du compteur")} /></div>
                <Input label={t("Adresse du logement")} value={f.propertyAddress} onChange={set("propertyAddress")} placeholder={t("Quartier, rue, repère, ville")} required />
                <FileInput label={t("Justificatifs (photos ou PDF)")} hint={t("Jusqu'à 4 fichiers de 3 Mo. Une photo de la façade aide aussi à la vérification.")} accept="image/jpeg,image/png,image/webp,application/pdf" max={4} value={f.propertyFiles} onChange={(propertyFiles) => setF({ ...f, propertyFiles })} isPrivate />
              </Step>
              <label className="flex items-start gap-2 text-sm text-ink"><input type="checkbox" className="mt-1" checked={f.accept} onChange={(e) => setF({ ...f, accept: e.target.checked })} />{t("J'accepte les conditions d'utilisation et la vérification de mon identité.")}</label>
              <Button type="submit" size="lg" loading={busy} disabled={!complete} icon="send">{t("Envoyer ma demande")}</Button>
            </form>
          </div>
        )}
    </Container></PageShell>
  );
}
