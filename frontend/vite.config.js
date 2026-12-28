import { fileURLToPath } from "node:url";
import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import tailwindcss from "@tailwindcss/vite";

const dir = (p) => fileURLToPath(new URL(p, import.meta.url));

export default defineConfig({
  plugins: [react(), tailwindcss()],
  resolve: { alias: { "@shared": dir("../shared"), "@": dir("./src") } },
  server: {
    port: 5180,
    strictPort: true, // message clair si le port est déjà pris
    fs: { allow: [dir("."), dir("../shared")] },
    // Le navigateur voit une seule adresse : le cookie de session marche partout.
    // API_TARGET est fourni par dev.js : le backend Spring Boot (port 8080) par défaut.
    proxy: { "/api": process.env.API_TARGET ?? "http://localhost:8080" },
  },
});
