// À lancer UNE fois pour préparer la base en ligne : npm run setup:online
// Crée les tables, les annonces d'exemple et ton compte administrateur.
import { get, insert, run, setup } from "./db.js";
import { hashPassword } from "./password.js";

const { ADMIN_EMAIL, ADMIN_PASSWORD, DATABASE_URL, TURSO_DATABASE_URL } = process.env;
if (!DATABASE_URL && !TURSO_DATABASE_URL) throw new Error("DATABASE_URL manque dans backend/.env.online");
await setup();
// Facultatif : ton propre compte administrateur (tous les droits).
if (ADMIN_EMAIL) {
  if (!/^\S+@\S+\.\S+$/.test(ADMIN_EMAIL) || (ADMIN_PASSWORD ?? "").length < 12) throw new Error("ADMIN_PASSWORD doit avoir 12 caractères minimum");
  const hash = hashPassword(ADMIN_PASSWORD);
  const found = await get("SELECT id FROM users WHERE email = ?", ADMIN_EMAIL);
  if (found) await run("UPDATE users SET role = 'ADMIN', password_hash = ?, deleted = 0, suspended = 0 WHERE id = ?", hash, found.id);
  else await insert("users", { first_name: "Admin", last_name: "Plateforme", email: ADMIN_EMAIL.toLowerCase(), password_hash: hash, role: "ADMIN" });
  // Un seul compte d'administration : le tien remplace celui de démonstration.
  await run("UPDATE users SET deleted = 1, role = 'CLIENT', email = 'supprime-' || id || '@invalid' WHERE role = 'ADMIN' AND email <> ? COLLATE NOCASE", ADMIN_EMAIL.toLowerCase());
}
const { n } = await get("SELECT COUNT(*) AS n FROM offers");
console.log(`Base en ligne prête : ${n} annonces.`);
process.exit(0);
