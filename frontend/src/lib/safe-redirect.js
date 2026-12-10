/** N'accepte que les chemins internes (évite les redirections ouvertes vers un autre site). */
export function safeNext(next, fallback = "/compte") {
  return typeof next === "string" &&
    next.startsWith("/") &&
    !next.startsWith("//") &&
    !next.startsWith("/\\") &&
    !next.startsWith("/connexion")
    ? next
    : fallback;
}

/** Tableau de bord de chaque compte : là où il arrive après s'être connecté. */
export function dashboardOf(user) {
  if (!user) return "/";
  if (user.role === "ADMIN") return "/admin";
  if (["PDG", "DIRECTEUR", "RECEPTIONNISTE"].includes(user.role) || user.isHost) return "/gestion";
  return "/compte";
}
