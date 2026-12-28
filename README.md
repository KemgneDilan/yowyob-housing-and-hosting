# Housing and Hosting

Une plateforme et un seul compte pour **HotelHub**, **House Renting** et **Room Renting**.

- `frontend/` : React + Tailwind (Vite, React Router), en `.jsx`
- `hh-platform-api/` : **l'API**, Spring Boot (WebFlux, R2DBC, PostgreSQL/PostGIS, Redis, Kafka), consommatrice du Kernel Yowyob. Voir [hh-platform-api/README.md](hh-platform-api/README.md).
- `backend/` : **ancien** backend Node.js (Express, SQLite), **débranché** : conservé pour référence, plus lancé ni déployé.
- `shared/` : calcul des prix et dates de l'ancien backend, encore importé par le frontend

## Lancer

1. L'API (Java 21, Docker) — détails dans [hh-platform-api/README.md](hh-platform-api/README.md) :

   ```bash
   cd hh-platform-api
   docker compose up -d postgres redis kafka
   ./mvnw spring-boot:run          # http://localhost:8080
   ```

2. Le site (Node.js 22.13 ou plus), dans un autre terminal :

   ```bash
   npm run setup   # la première fois seulement
   npm run dev     # http://localhost:5180, /api est relayé vers http://localhost:8080
   ```

**Attention :** le frontend appelle encore les routes de l'ancien backend Node (`/api/auth/...`, `/api/offers`...). Tant qu'il n'est pas rebranché sur la nouvelle API, ses écrans qui lisent des données ne fonctionnent pas. Pour comparaison seulement, `npm run setup:ancien-backend` puis `npm run dev:ancien-backend` relancent l'ancien couple Node + site.

## Comptes de démonstration (mot de passe : `demo1234`)

| Rôle | E-mail |
|---|---|
| Voyageur (identité déjà vérifiée) | `demo@housing.cm` |
| Hôte House Renting | `hote.maison@housing.cm` |
| Hôte Room Renting | `hote@housing.cm` |
| Gérant d'hôtel (tous les pouvoirs sur son hôtel) | `directeur@housing.cm` |
| Réceptionniste (réservations seulement) | `reception@housing.cm` |
| PDG (propriétaire des hôtels) | `pdg@housing.cm` |
| Administrateur (tous les droits, finances comprises) | `admin@housing.cm` |

Après connexion, chacun arrive sur son tableau de bord : `/compte` (voyageur), `/gestion` (hôte, gérant, réceptionniste, PDG), `/admin` (administrateur).
Un nouveau voyageur doit faire vérifier son identité (pièce + vidéo du visage) par l'administrateur avant sa première réservation.

Les données sont dans `backend/data/`. Une base existante est mise à jour toute seule au démarrage (nouvelles colonnes, ancien super-administrateur devenu administrateur). Pour repartir de zéro : arrêter l'API et supprimer ce dossier.

Tests des règles métier : `cd backend && npm test`

## Mettre en ligne

- **API** : Docker Compose derrière le Traefik Yowyob, sur `https://hh.yowyob.com/hh-platform-api` (voir [hh-platform-api/README.md](hh-platform-api/README.md)).
- **Site** : Vercel. `vercel.json` relaie désormais `/api/*` vers l'API Spring Boot ; `.vercelignore` exclut `api/` et `backend/`, qui ne sont plus déployés.

### Ancienne mise en ligne Node (Vercel + Turso), conservée pour mémoire

1. Créer une base sur https://turso.tech et copier son adresse et son jeton.
2. Copier `backend/.env.example` en `backend/.env.online` et le remplir.
3. Préparer la base, une seule fois : `cd backend && npm run setup:online`
4. Importer le dépôt sur https://vercel.com/new et y mettre `DATABASE_URL`, `DATABASE_AUTH_TOKEN` et `AUTH_SECRET`.

En ligne, les comptes d'exemple n'ont pas le mot de passe `demo1234`. Si `ADMIN_EMAIL` est renseigné, ce compte devient le seul administrateur (celui de démonstration est retiré). Une base en ligne déjà créée est mise à jour automatiquement au premier appel de l'API.

## Où modifier quoi ?

| Je veux changer… | Fichier |
|---|---|
| Couleurs, textes, images d'un service | `frontend/src/config/platforms.js` |
| Une page | `frontend/src/pages/` |
| Un bouton, une carte, la navbar… | `frontend/src/design-system/` |
| Les adresses des pages | `frontend/src/App.jsx` |
| Afficher ou cacher les prix, délais de réponse et de paiement, position protégée | `shared/price-units.js` |
| Les témoignages et les textes des services | `frontend/src/config/content.js` |
| La traduction anglaise | `frontend/src/i18n/en.js` |
| Les règles de réservation, de contribution, la sécurité | `hh-platform-api/` (voir son README) |
