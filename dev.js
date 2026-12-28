// Lance le site. L'API est désormais le backend Spring Boot (hh-platform-api), à démarrer à part :
//   cd hh-platform-api && docker compose up -d postgres redis kafka && ./mvnw spring-boot:run
// L'ancien backend Node (dossier backend/) est débranché mais conservé : `npm run dev:ancien-backend`
// le relance avec le site, pour comparaison uniquement.
import { spawn } from "node:child_process";
import path from "node:path";

const legacy = process.argv.includes("--ancien-backend");
const viteArgs = process.argv.slice(2).filter((a) => a !== "--ancien-backend");
const legacyPort = "4000";
// Le proxy de Vite (frontend/vite.config.js) lit API_TARGET pour savoir où envoyer /api.
const apiTarget = legacy ? `http://localhost:${legacyPort}` : (process.env.API_TARGET ?? "http://localhost:8080");
const children = [];
let stopping = false;

function stop(code) {
  if (stopping) return;
  stopping = true;
  for (const c of children) c.kill("SIGTERM");
  process.exitCode = code;
}

function run(name, dir, args, env = {}) {
  const child = spawn(process.execPath, args, {
    cwd: path.join(import.meta.dirname, dir),
    env: { ...process.env, ...env },
    stdio: "inherit",
  });
  child.on("error", (e) => console.error(`${name} : ${e.message}`));
  child.on("exit", (code) => {
    if (!stopping) console.error(`\n${name} s'est arrêté : on arrête tout. Regarde le message ci-dessus.`);
    stop(code ?? 1);
  });
  children.push(child);
}

process.on("SIGINT", () => stop(0));
process.on("SIGTERM", () => stop(0));

if (legacy) {
  run("L'ancien backend Node", "backend", ["--env-file-if-exists=.env", "server.js"], { PORT: legacyPort });
  for (let i = 0; i < 50 && !stopping; i++) {
    const ok = await fetch(`http://localhost:${legacyPort}/api/auth/me`).then((r) => r.ok, () => false);
    if (ok) break;
    await new Promise((r) => setTimeout(r, 200));
  }
} else {
  const up = await fetch(`${apiTarget}/actuator/health`).then((r) => r.ok, () => false);
  if (!up) console.warn(`\nL'API Spring Boot ne répond pas sur ${apiTarget} : démarre hh-platform-api (voir son README).\n`);
}
if (!stopping) run("Le site", "frontend", ["node_modules/vite/bin/vite.js", ...viteArgs], { API_TARGET: apiTarget });
