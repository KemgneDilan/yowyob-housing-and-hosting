// Vérification d'identité : photo de la pièce (recto, verso) et courte vidéo du visage.
// Demandée avant la première réservation, et dans le dossier pour devenir hôte.
import { useEffect, useRef, useState } from "react";
import { api } from "@/services/api";
import { usePrefs } from "@/lib/prefs";
import { useAuth } from "@/hooks/auth";
import { useAction } from "@/hooks/useAction";
import { Button } from "@/design-system/ui/Button";
import { FileInput, Input, Select } from "@/design-system/ui/Form";
import { Alert } from "@/design-system/ui/primitives";
import { Icon } from "@/design-system/ui/Icon";

const SECONDS = 5;
const TYPES = ["video/webm;codecs=vp8", "video/webm", "video/mp4"];

/** Enregistre 5 secondes de vidéo avec la caméra avant de l'appareil, puis l'envoie en privé. */
export function FaceVideo({ value, onChange }) {
  const { t } = usePrefs();
  const live = useRef(null);
  const [stream, setStream] = useState(null);
  const [left, setLeft] = useState(0);
  const [run, busy] = useAction();
  const [problem, setProblem] = useState("");
  useEffect(() => () => stream?.getTracks().forEach((x) => x.stop()), [stream]);
  useEffect(() => { if (live.current && stream) live.current.srcObject = stream; }, [stream]);
  const canRecord = typeof window !== "undefined" && !!navigator.mediaDevices?.getUserMedia && typeof MediaRecorder !== "undefined";

  async function open() {
    setProblem("");
    try { setStream(await navigator.mediaDevices.getUserMedia({ video: { facingMode: "user", width: { ideal: 480 } }, audio: false })); }
    catch { setProblem(t("Impossible d'ouvrir la caméra. Autorisez-la dans votre navigateur, ou envoyez une vidéo enregistrée avec votre téléphone.")); }
  }
  function record() {
    const type = TYPES.find((x) => MediaRecorder.isTypeSupported?.(x)) ?? "";
    const rec = new MediaRecorder(stream, { ...(type && { mimeType: type }), videoBitsPerSecond: 600_000 });
    const parts = [];
    rec.ondataavailable = (e) => e.data.size && parts.push(e.data);
    rec.onstop = () => {
      stream.getTracks().forEach((x) => x.stop());
      setStream(null);
      const blob = new Blob(parts, { type: (rec.mimeType || type || "video/webm").split(";")[0] });
      run(async () => onChange(await api.upload(new File([blob], "visage", { type: blob.type }), true)), "Vidéo enregistrée");
    };
    rec.start();
    setLeft(SECONDS);
    const timer = setInterval(() => setLeft((n) => { if (n <= 1) { clearInterval(timer); rec.stop(); return 0; } return n - 1; }), 1000);
  }

  return (
    <div className="grid gap-3">
      <p className="text-xs font-semibold tracking-wide text-ink uppercase">{t("Vidéo de votre visage")}</p>
      <p className="text-sm text-muted">{t("Regardez la caméra, puis tournez lentement la tête à gauche et à droite. La vidéo dure 5 secondes et n'est vue que par l'équipe de vérification.")}</p>
      {value && !stream && (
        <div className="flex flex-wrap items-center gap-3">
          <video src={value} controls className="h-40 rounded-control bg-black" />
          <Button size="sm" variant="ghost" icon="undo" onClick={() => onChange("")}>{t("Recommencer")}</Button>
        </div>
      )}
      {stream && (
        <div className="relative w-fit overflow-hidden rounded-card bg-black">
          <video ref={live} autoPlay muted playsInline className="h-56 -scale-x-100" />
          <div className="pointer-events-none absolute inset-6 rounded-[50%] border-2 border-dashed border-white/70" />
          {left > 0 && <span className="absolute top-2 left-2 flex items-center gap-1.5 rounded-full bg-red-600 px-2.5 py-1 text-xs font-semibold text-white"><span className="size-2 animate-pulse rounded-full bg-white" />{left} s</span>}
        </div>
      )}
      {!value && (
        <div className="flex flex-wrap gap-2">
          {canRecord && !stream && <Button size="sm" icon="camera" onClick={open}>{t("Ouvrir la caméra")}</Button>}
          {stream && !left && <Button size="sm" variant="danger" icon="video" onClick={record}>{t("Enregistrer 5 secondes")}</Button>}
          {busy && <span className="flex items-center gap-2 text-sm text-muted"><Icon name="loader" className="animate-spin" />{t("Envoi…")}</span>}
        </div>
      )}
      {problem && <Alert>{problem}</Alert>}
      {!value && !stream && <FileInput label={t("Ou envoyez une vidéo (4 Mo maximum)")} accept="video/mp4,video/webm" capture="user" max={1} value={[]} onChange={(v) => v[0] && onChange(v[0])} isPrivate />}
    </div>
  );
}

const EMPTY = { docType: "Carte nationale d'identité", docNumber: "", files: [], video: "" };
export const emptyIdentity = () => ({ ...EMPTY });
export const identityReady = (v) => v.docNumber.trim() && v.files.length > 0 && v.video;

/** Champs de la vérification : à mettre dans un formulaire plus grand (devenir hôte) ou seuls. */
export function IdentityFields({ value, onChange }) {
  const { t } = usePrefs();
  const set = (k) => (e) => onChange({ ...value, [k]: e.target.value });
  return (
    <div className="grid gap-5">
      <div className="grid gap-4 sm:grid-cols-2">
        <Select label={t("Pièce d'identité")} value={value.docType} onChange={set("docType")} options={["Carte nationale d'identité", "Passeport", "Carte de séjour", "Permis de conduire"].map((d) => ({ value: d, label: t(d) }))} />
        <Input label={t("Numéro de la pièce")} value={value.docNumber} onChange={set("docNumber")} required />
      </div>
      <FileInput label={t("Photos de la pièce (recto et verso)")} hint={t("Photo nette, sans reflet. Visible uniquement par l'équipe de vérification.")} max={2} value={value.files} onChange={(files) => onChange({ ...value, files })} isPrivate />
      <FaceVideo value={value.video} onChange={(video) => onChange({ ...value, video })} />
    </div>
  );
}

/** État de la vérification, puis formulaire si elle reste à faire. */
export function IdentityCheck({ onSent, intro }) {
  const { t } = usePrefs();
  const { user, refresh } = useAuth();
  const [v, setV] = useState(emptyIdentity);
  const [run, busy] = useAction();
  if (user.idStatus === "APPROVED") return <Alert tone="info"><span className="inline-flex items-center gap-1.5"><Icon name="badge-check" size={16} className="text-primary" />{t("Identité vérifiée.")}</span></Alert>;
  if (user.idStatus === "PENDING") return (
    <div className="grid gap-3 text-center">
      <span className="mx-auto grid size-14 place-items-center rounded-full bg-surface-alt text-primary"><Icon name="hourglass" size={26} /></span>
      <p className="font-display text-xl text-ink">{t("Vérification en cours")}</p>
      <p className="text-sm text-muted">{t("Notre équipe examine vos pièces, en général dans la journée. Vous recevrez une notification et pourrez alors réserver.")}</p>
      <Button variant="outline" size="sm" className="mx-auto" icon="undo" onClick={refresh}>{t("Actualiser")}</Button>
    </div>
  );
  return (
    <form className="grid gap-5" onSubmit={async (e) => { e.preventDefault(); if (await run(() => api.post("/identity", v), "Pièces envoyées")) { const u = await refresh(); onSent?.(u); } }}>
      {intro !== false && <p className="text-sm text-muted">{t(intro ?? "Pour la sécurité de nos hôtes, chaque voyageur fait vérifier son identité une seule fois, avant sa première réservation.")}</p>}
      {user.idStatus === "REJECTED" && <Alert>{t("Votre précédente vérification n'a pas abouti. Renvoyez une photo nette et une nouvelle vidéo.")}</Alert>}
      <IdentityFields value={v} onChange={setV} />
      <Button type="submit" loading={busy} disabled={!identityReady(v)} icon="shield">{t("Envoyer pour vérification")}</Button>
    </form>
  );
}
