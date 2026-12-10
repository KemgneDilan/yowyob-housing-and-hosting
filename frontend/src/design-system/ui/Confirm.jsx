// Boîte de confirmation soignée, à la place des fenêtres du navigateur (confirm / prompt).
// const confirm = useConfirm();
// const ok = await confirm({ title, message, details, tone: "danger", confirmLabel, input: { label } });
// → false si la personne renonce, sinon { value } (texte saisi, s'il y a un champ).
import { createContext, useCallback, useContext, useRef, useState } from "react";
import { cn } from "@shared/format.js";
import { usePrefs } from "@/lib/prefs";
import { Modal } from "./Modal";
import { Button } from "./Button";
import { Textarea } from "./Form";
import { Icon } from "./Icon";

const Ctx = createContext(async () => false);
const TONES = {
  danger: ["warning", "bg-red-50 text-red-600 ring-red-100 dark:bg-red-500/15"],
  primary: ["info", "bg-surface-alt text-primary ring-line"],
};

export function ConfirmProvider({ children }) {
  const { t } = usePrefs();
  const [ask, setAsk] = useState(null);
  const [value, setValue] = useState("");
  const done = useRef(null);
  const confirm = useCallback((o) => new Promise((resolve) => { done.current = resolve; setValue(""); setAsk(o); }), []);
  const close = (result) => { done.current?.(result); done.current = null; setAsk(null); };
  const [icon, ring] = TONES[ask?.tone ?? "primary"];
  return (
    <Ctx.Provider value={confirm}>
      {children}
      <Modal open={!!ask} onClose={() => close(false)}>
        {ask && (
          <form className="-mt-12 flex flex-col items-center text-center" onSubmit={(e) => { e.preventDefault(); if (!ask.input?.required || value.trim()) close({ value: value.trim() }); }}>
            <span className={cn("mb-4 grid size-14 place-items-center rounded-full ring-8", ring)}><Icon name={ask.icon ?? icon} size={26} /></span>
            <h2 className="font-display text-2xl text-ink">{t(ask.title)}</h2>
            {ask.message && <p className="mt-2 max-w-sm text-sm text-muted">{typeof ask.message === "string" ? t(ask.message) : ask.message}</p>}
            {ask.details && <div className="mt-5 w-full rounded-control border border-line bg-surface-alt p-4 text-left text-sm text-ink">{ask.details}</div>}
            {ask.input && <div className="mt-5 w-full text-left"><Textarea label={t(ask.input.label)} rows={3} value={value} onChange={(e) => setValue(e.target.value)} placeholder={ask.input.placeholder ? t(ask.input.placeholder) : undefined} required={ask.input.required} /></div>}
            <div className="mt-6 grid w-full gap-2 sm:grid-cols-2">
              <Button variant="outline" onClick={() => close(false)}>{t(ask.cancelLabel ?? "Retour")}</Button>
              <Button type="submit" variant={ask.tone === "danger" ? "danger" : "primary"}>{t(ask.confirmLabel ?? "Confirmer")}</Button>
            </div>
          </form>
        )}
      </Modal>
    </Ctx.Provider>
  );
}
export const useConfirm = () => useContext(Ctx);
