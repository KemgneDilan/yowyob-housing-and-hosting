# hh-platform-api

API de **H&H Platform** (maisons d'hôtes et chambres d'hôtes, V0), générée par Yowyob Initializr
(devstarter v4.3.0, gabarit `backend-spring-hexagonal`) et consommatrice du Kernel Yowyob.

- Règles d'architecture : [ARCHITECTURE_CONTRACT.md](ARCHITECTURE_CONTRACT.md)
- Choix faits pendant le développement : [docs/DECISIONS.md](docs/DECISIONS.md)

## Stack

- Java 21, Spring Boot 4.0.6, architecture hexagonale
- WebFlux, R2DBC, PostgreSQL 16 + PostGIS + btree_gist, Liquibase
- Redis (Lettuce) : cache, verrous, idempotence
- Kafka (Reactor Kafka) : événements, consommateurs, DLQ
- Resilience4j : disjoncteur devant le Kernel
- Sécurité : JWT RS256 du Kernel, validé par JWKS (l'API n'émet jamais de jeton)

## Démarrer en local

```bash
cp .env.example .env                       # puis renseigner KERNEL_API_KEY, KERNEL_TENANT_ID…
docker compose up -d postgres redis kafka  # DB_PUBLISHED_PORT=55432 si 5432 est déjà pris
./mvnw spring-boot:run                     # lit .env ; Liquibase crée le schéma au démarrage
curl localhost:8080/actuator/health
```

Documentation interactive : http://localhost:8080/swagger-ui.html

### Sans accès au Kernel (développement)

Tant que le tenant et la clé ne sont pas validés par l'équipe Kernel :

```bash
HH_KERNEL_STUB=true HH_JWT_PUBLIC_KEY_LOCATION=file:.dev-keys/public.pem ./mvnw spring-boot:run
TOKEN=$(scripts/dev-jwt.sh)                                  # invité
ADMIN=$(scripts/dev-jwt.sh "" ANNOUNCE_MODERATE,LITIGE_RESOLVE)  # administrateur
curl -H "Authorization: Bearer $TOKEN" localhost:8080/api/notifications
```

`HH_KERNEL_STUB=true` remplace les appels au Kernel par des adaptateurs simulés. Chaque utilisateur
reçoit alors un BusinessActor approuvé, et les fichiers ne sont pas conservés. **Jamais en production.**

## Tests

```bash
./mvnw test     # tests unitaires + 6 tests d'intégration (Testcontainers : PostGIS, Redis, Kafka ; WireMock)
```

| Test | Garantie |
|---|---|
| `ConcurrenceReservationIT` | 50 demandes simultanées sur les mêmes dates : 1 × 201, 49 × 409, aucune 5xx (I1) |
| `IdempotenceIT` | Une clé rejouée 5 fois donne 1 seule réservation et 5 réponses identiques. Une clé réutilisée pour une autre demande donne 422 (I8) |
| `RaceConditionIT` | Acceptation et expiration simultanées : un seul gagnant, jamais les deux (10 répétitions) |
| `ExifPurgeIT` | Une photo avec GPS arrive dans file-core sans aucune métadonnée GPS (I6) |
| `CrossCheckMaintenanceIT` | Un blocage ne peut pas chevaucher une réservation, et inversement (triggers, I1) |
| `CircuitBreakerIT` | Kernel en 503 : le disjoncteur s'ouvre, puis l'API répond 503 sans appeler le Kernel |

Sans Docker, les tests d'intégration sont ignorés et les tests unitaires tournent seuls.

## Organisation (hexagone unique, comme le gabarit)

```text
com.yowyob.hh
├── domain            modèle pur (aucune dépendance Spring) : Hebergement (abstrait) → MaisonEntiere,
│                     ChambreHotes ; Annonce, Reservation, Blocage, Periode, Charges… ; stratégie de contribution
├── application
│   ├── port/in       26 cas d'utilisation (UC1 à UC24, plus l'audit et le traitement des événements)
│   ├── port/out      dépôts, clients Kernel, événements, cache, verrou, transaction
│   └── service       implémentation des cas d'utilisation
├── adapter
│   ├── in/web        10 contrôleurs REST, DTO, sécurité (TenantContextFilter → JwtAuthFilter → JwtRS256Validator)
│   ├── in/scheduler  ExpirationScheduler (UC17), CompletionScheduler (UC18)
│   ├── in/messaging  MaintenanceConsumer (UC14b), NotificationConsumer (UC7)
│   ├── out/persistence  R2DBC (entités, repositories, adaptateurs)
│   ├── out/kernel    14 clients GÉNÉRÉS (non modifiés) + adaptateurs RT-Comops (Actor, File, Admin, Settings)
│   ├── out/messaging Kafka (publication, sujets, DLQ)
│   └── out/cache     Redis (cache, verrou distribué)
└── config            Spring (Redis, Kafka, transactions, sécurité, Resilience4j, OpenAPI…)
```

## API (préfixe `/api`)

| Cas d'utilisation | Route |
|---|---|
| UC1 Rechercher (public) | `GET /search?ville=&lat=&lng=&rayonKm=&arrivee=&depart=&nbPersonnes=&budgetMax=` |
| UC2 Fiche annonce (public) | `GET /annonces/{id}?arrivee=&depart=` |
| UC3 Calendrier (public) | `GET /hebergements/{id}/calendrier?mois=2027-01` |
| UC4 Demander une réservation | `POST /reservations` (en-tête `Idempotency-Key`) |
| UC5 Annuler / UC6 Mes réservations | `POST /reservations/{id}/cancel`, `GET /reservations/mes-reservations` |
| UC7 Notifications | `GET /notifications`, `PATCH /notifications/{id}/lire` |
| UC8 Accepter / refuser | `POST /reservations/{id}/accepter`, `POST /reservations/{id}/refuser` |
| UC9 Mes annonces | `GET /annonces/mes-annonces` |
| UC10 Créer (assistant) / soumettre | `POST /annonces` (JSON ou multipart `annonce` + `photos`), `POST /annonces/{id}/soumettre` |
| UC11 Archiver / UC12 Masquer | `PATCH /annonces/{id}/archiver`, `/masquer`, `/republier` |
| UC13 Contributions et charges | `POST /annonces/{id}/contributions`, `POST /hebergements/{id}/charges` |
| UC14a Bloquer des dates | `POST /hebergements/{id}/blocages`, `POST /blocages/{id}/terminer` |
| UC15 Modérer (`ANNOUNCE_MODERATE`) | `POST /admin/annonces/{id}/valider`, `/rejeter`, `/suspendre` |
| UC16 Trancher un litige (`LITIGE_RESOLVE`) | `POST /admin/reservations/{id}/trancher` |
| UC20 Modifier / UC21 Photos | `PATCH /annonces/{id}`, `POST`, `PATCH` et `DELETE /annonces/{id}/photos` |
| UC22 Tableau de bord | `GET /hebergements/mes-hebergements?vue=carte\|tableau` |
| UC23 Modifier / UC24 Retirer | `PATCH /hebergements/{id}`, `DELETE /hebergements/{id}` (retrait logique) |
| Audit | `GET /admin/audit` |

UC14b (maintenance après séjour), UC17 (expiration) et UC18 (fin de séjour) sont automatiques. UC19
(l'authentification) est assurée par auth-core.

## Kernel

Le Kernel est appelé en HTTP pour 4 cores : actor, file, administration et settings. notification-core
est utilisé en plus pour relayer les e-mails et SMS (désactivé par défaut). auth, roles et kernel sont
de passage : JWT, permissions et `X-Tenant-Id`. Chaque appel porte `X-Client-Id`, `X-Api-Key`,
`X-Tenant-Id`, plus le `Authorization: Bearer` de l'utilisateur et `X-Organization-Id` si connus.

Les 14 clients générés et `API_USAGE.md` ne sont pas modifiés. Si un module change, relancer
`yowyob sync` côté initializr.

## Production Yowyob

`docker-compose.yml` est réservé au développement local : il lance PostgreSQL/PostGIS, Redis et
Kafka. En production, utiliser exclusivement `docker-compose.prod.yml` : PostgreSQL/PostGIS y est dédié,
Redis et Kafka sont partagés et renseignés dans le `.env`. Les choix effectifs sont consignés dans
`.yowyob/infrastructure.yaml`. La CI refuse toute création non déclarée, et Traefik reste partagé.

Le `.env` de production n'est jamais commité. Un DevOps le crée avec le playbook
`yowyob/deployment-platform/ansible/playbooks/provision-env.yml`, à partir d'un Ansible Vault situé
hors du dépôt. Seul `.env.example`, sans secret, est versionné. `.dockerignore` tient `.env` hors de
l'image.

Une même image peut tourner en plusieurs rôles :
- `HH_SCHEDULERS_ENABLED=false` donne une réplique API sans tâches planifiées ;
- `HH_KAFKA_CONSUMERS_ENABLED=false` donne une réplique sans consommateurs.
