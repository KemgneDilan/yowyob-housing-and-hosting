// Photo de profil, ou initiale sur fond de couleur si la personne n'en a pas.
import { cn } from "@shared/format.js";

export function Avatar({ src, name = "", size = "size-10", className }) {
  return src
    ? <img src={src} alt="" className={cn("shrink-0 rounded-full object-cover", size, className)} />
    : <span aria-hidden className={cn("grid shrink-0 place-items-center rounded-full bg-primary font-semibold text-on-primary", size, className)}>{name.trim()[0]?.toUpperCase() ?? "?"}</span>;
}
