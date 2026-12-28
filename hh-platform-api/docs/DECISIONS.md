# Décisions prises pendant la construction de hh-platform-api

Ce registre recense les choix faits pendant la mise en œuvre du pack de 23 prompts, chaque fois que
les sources se contredisaient ou ne disaient rien. Ces sources sont :
- le modèle devstarter ;
- le document « Contexte du backend » ;
- les 5 diagrammes V0 ;
- le pack de prompts.

Ordre de priorité appliqué : les diagrammes et le pack de prompts d'abord, puis le contexte. La
conception reste toujours centrée sur le Kernel : ce que le Kernel sait faire, H&H ne le refait pas.

Mise à jour : 20 décembre 2026.

## 1. Structure

| # | Décision | Pourquoi |
|---|---|---|
| S1 | **Un seul hexagone**, celui du gabarit (`domain`, `application/port/in\|out`, `application/service`, `adapter/in\|out`, `config`), au lieu de `domain/entities` et `application/strategy\|scheduler\|consumer` demandés par les prompts 3, 5, 18 et 19. | Respecter le modèle généré et le diagramme hexagonal. Les entités R2DBC annotées `@Table` vont dans `adapter/out/persistence`, comme `SampleItemEntity` ; le domaine reste sans Spring. Les tâches planifiées et les consommateurs sont des adaptateurs d'entrée. |
| S2 | Le domaine est en **classes pures** : `Hebergement` est abstrait, `MaisonEntiere` et `ChambreHotes` en héritent. Un seul point d'extension pour la V1 : `Hebergement.reconstituer`. `CHAMBRE_HOTEL` existe en base et dans l'énumération, mais aucune classe ne lui correspond (il produit l'erreur « prévu pour la V1 »). | Contrat §2. |
| S3 | La stratégie de contribution est **synchrone** et fait partie du domaine : `BigDecimal calculerParticipation(Hebergement, Periode, regles)`, au lieu de `Mono` et d'une entité R2DBC (prompt 5). | Un calcul pur n'a rien de réactif. Le domaine ne dépend pas de la persistance. |
| S4 | Les transactions passent par un **port** `TransactionOperator`, dont l'adaptateur utilise le `TransactionalOperator` de Spring. | C'est la classe du diagramme technique. L'application ne dépend pas de spring-tx, et le contrat §4 reste respecté. |
| S5 | `SampleItem` (code, test, changeset) est **supprimé**. | Code d'exemple. Aucune base n'était encore déployée. |
| S6 | Il y a **26 interfaces de cas d'utilisation** : UC1 à UC24 (UC13 en deux, charges et règles), plus l'audit et le traitement des événements. | Diagramme hexagonal : « 24 UseCase interfaces ». |

## 2. Kernel (RT-Comops)

| # | Décision | Pourquoi |
|---|---|---|
| K1 | Les **14 clients générés ne sont pas modifiés** (vérifié octet par octet). Les adaptateurs du diagramme (`RTComopsActorClient`, `RTComopsFileClient`, `RTComopsAdminClient`, `RTComopsSettingsClient`) s'appuient sur eux. | Contrat §7 : ne pas réécrire de client RT-Comops. |
| K2 | Le jeton de l'utilisateur et `X-Organization-Id` sont ajoutés par un **`BeanPostProcessor`** (`KernelWebClientEnricher`), qui complète le `WebClient` généré sans toucher son fichier. Le contexte transite par le contexte Reactor. | Sans le jeton utilisateur, le Kernel répond 401 (vérifié en direct). |
| K3 | Le **BusinessActor** de l'hôte est lu par `GET /api/actors/me` avec le jeton de l'utilisateur, puis mis en cache Redis 5 minutes. Il est créé par `POST /api/actors/onboarding` au premier assistant UC10, et **approuvé** par `POST /api/administration/governance/business-actors/{id}` quand l'administrateur valide la première annonce. | Le JWT du Kernel ne porte pas le BusinessActor ; c'est le contrat observé dans les projets Yowyob publics (easy-rental). RG-07 : validation unique, portée par le Kernel. |
| K4 | Pour accepter ou refuser une demande (UC8), le BusinessActor doit avoir un statut de gouvernance **APPROVED** (réglable par `hh.kernel.business-actor-valid-statuses`). | Prompt 7 : « BusinessActor invalide → 403 ». |
| K5 | Les **claims JWT** lus sont `sub`, `principal`, `tid`, `oid`, `actorId` (ou `actor`), `permissions` et `roles`. Les droits d'administration sont `ANNOUNCE_MODERATE` (UC15), `LITIGE_RESOLVE` (UC16) et `AUDIT_READ`. | Claims observés dans easy-rental. Les droits sont ceux des prompts 13 et 20 ; ils doivent être créés dans roles-core. |
| K6 | Un **disjoncteur** Resilience4j est configuré à la main : fenêtre de 10 appels, 50 % d'échecs, 30 s d'ouverture. Seules les pannes (5xx, 429, délai dépassé, connexion refusée) le déclenchent ; un refus 4xx ne l'ouvre pas. L'`errorCode` du Kernel est conservé dans le message. | `resilience4j-spring-boot3` vise Spring Boot 3, d'où le cœur et l'opérateur Reactor seulement. |
| K7 | Les **e-mails et SMS** (`EmailService`, `SmsService`) passent par **notification-core** (`POST /api/notifications/deliveries`), désactivés par défaut (`HH_NOTIFICATIONS_EXTERNES`). Les notifications in-app sont stockées par H&H, comme le prévoient le diagramme et le prompt 17. | Conception centrée sur le Kernel : aucun fournisseur d'e-mail ou de SMS chez H&H. |
| K8 | Les **références** (RES-, ANN-, HEB-, BLQ-) viennent de settings-core (séquences), avec un repli local unique si le Kernel ne répond pas. Les délais (RG-05, RG-06) se lisent dans settings-core, avec repli sur la configuration. | Le diagramme a `genererNumero` et `getParametre`. Une panne du Kernel ne doit pas bloquer une réservation. |
| K9 | Des **adaptateurs Kernel simulés** existent (`HH_KERNEL_STUB=true`), pour le développement uniquement. | Le tenant et la validation de la ClientApplication sont en attente. Il faut pouvoir faire une démonstration de bout en bout. |
| K10 | UC16 (litiges) et l'objet Avis restent **chez H&H** ; dispute-core et ratings-core ne sont pas appelés en V0. | Diagramme V0 : 4 cores en HTTP seulement ; `LitigeService` interne. |

## 3. Base de données

| # | Décision | Pourquoi |
|---|---|---|
| B1 | `sejour`, `periode` (DATERANGE) et `localisation_gps` (GEOGRAPHY) sont des **colonnes générées**, calculées à partir de dates et de latitude/longitude. L'application ne manipule que des `LocalDate` et des `double`. Le prompt 3 voulait des `String`. | R2DBC ne sait ni lire ni écrire ces types. Les contraintes EXCLUDE portent sur les colonnes générées. |
| B2 | Les **triggers** de contrôle croisé prennent un **verrou consultatif par hébergement** et lèvent `23P01` (exclusion_violation). Ils recalculent l'intervalle à partir des dates. | Sans le verrou, une réservation et un blocage insérés en même temps passeraient tous les deux. Dans un trigger BEFORE, une colonne générée vaut encore NULL. Le code 23P01 donne le même 409 que la contrainte EXCLUDE. |
| B3 | Colonnes **ajoutées** au DDL du prompt 2 : `reference` (4 tables) ; `ville`, `quartier`, `point_repere`, `latitude`, `longitude` (hébergement) ; `nb_personnes`, `idempotency_key` + UNIQUE (réservation) ; `motif_moderation` (annonce) ; `event_id` + UNIQUE (notification). | Domaine V0 (Localisation, référence), prompt 16 (capacité contre réservations à venir), I8 (clé UNIQUE), prompt 13 (motif), idempotence des consommateurs. |
| B4 | **PostgreSQL 16 + PostGIS 3.5** (`postgis/postgis:16-3.5-alpine`), en local comme en production. | Version du diagramme de déploiement. L'image `postgres:18` générée n'avait ni PostGIS ni btree_gist, et attendait le volume ailleurs. |
| B5 | Le **changeset d'exemple** généré est retiré ; le schéma vit dans `001_create_tables.sql`, en 13 changesets. | — |

## 4. Règles métier précisées

| # | Décision | Pourquoi |
|---|---|---|
| M1 | La **participation** vaut `contributionBase × nuits`, avec `contributionBase = (eau + électricité + internet + ménage) / nuitsOuvrables`. Les règles de contribution (UC13) sont enregistrées et exposées mais **pas appliquées en V0**. | Prompt 5 : « juste base × nuits ». Une participation aux frais ne doit pas dépasser les charges réelles (sens juridique de PARTAGE_DE_FRAIS). |
| M2 | Une demande n'est acceptée que si l'hébergement a une **annonce PUBLIEE** liée (RG-15). L'arrivée doit être **au plus tôt demain**, à l'heure de Douala. La **date limite** de réponse est la plus proche de deux échéances : maintenant + 24 h, ou le début du jour d'arrivée. | Pas de demande sur une annonce masquée ou archivée. Une demande ne doit pas rester en attente après le début du séjour. |
| M3 | **Soumettre** une annonce exige une description, des charges renseignées (contribution de base > 0) et la purge EXIF. Une annonce sans photo est considérée comme purgée. | RG-10, I6. |
| M4 | **Modifier** un titre, une description ou un type sur une annonce PUBLIEE, MASQUEE ou SUSPENDUE la renvoie en SOUMISE (réponse 202). Sur une annonce REJETEE, la modification la ramène en BROUILLON. Gérer les photos ne déclenche pas de remodération. | Prompt 15, cycle de vie du contexte. |
| M5 | **Maintenance automatique** (UC14b) : une nuit à partir du jour du départ. Elle est ignorée si l'invité suivant arrive ce jour-là, et elle est idempotente. | Le calendrier passe avant l'entretien automatique. Un événement relu ne double pas le blocage. |
| M6 | L'**idempotence** est demandée par l'en-tête `Idempotency-Key` ou le champ `idempotencyKey`. Un rejeu renvoie **la même réponse, 201 compris**, avec `Idempotent-Replayed: true`. Une clé réutilisée pour **une autre demande** est refusée (422). Si Redis est perdu, la contrainte UNIQUE en base renvoie l'original. | Prompt 21 (5 × 201) ; pratique courante des API d'idempotence. |
| M7 | **Expiration et fin de séjour** : une seule instruction SQL par lot (`FOR UPDATE SKIP LOCKED` + UPDATE + jointure), et un événement par réservation au lieu d'un événement groupé « ReservationsExpired ». | Sûr avec plusieurs répliques. Les notifications sont adressées à chaque intéressé. |
| M8 | **Recherche** en une seule requête SQL : annonces publiées, disponibilité (réservations et blocages), rayon (ST_DWithin), budget. La clé de cache est construite explicitement, et non par `hashCode`. | Le prompt filtrait la disponibilité en mémoire après coup, ce qui fausse la pagination. Un `hashCode` peut entrer en collision. |
| M9 | **Positions** : la fiche et la recherche donnent une position publique sur une grille d'environ 330 m (RG-13) ; le tableau de bord de l'hôte arrondit à 2 décimales (prompt 12). | — |
| M10 | Marquer lue une notification **déjà lue** renvoie 200 (idempotent). Le prompt 17 prévoyait 404. | Une requête PATCH doit pouvoir être répétée. |
| M11 | La **suppression d'une photo** se fait par `DELETE /api/annonces/{id}/photos?ref=…`. | Un corps de requête dans un DELETE est mal pris en charge. |

## 5. Technique

| # | Décision | Pourquoi |
|---|---|---|
| T1 | Les **événements Kafka** sont publiés après validation, **sans attendre** l'accusé de réception (envoi détaché, erreurs journalisées). **Limite connue** : sans outbox transactionnelle, un événement peut se perdre si Kafka tombe au moment de l'envoi. L'outbox reste la suite logique. | La réponse HTTP ne doit pas dépendre de Kafka. |
| T2 | Les sujets Kafka sont **préfixés `hh.`** (`hh.reservation-events`…) et créés au démarrage s'ils manquent. Les consommateurs réessaient 3 fois, puis envoient le message dans `hh.dlq-events`. | Le Kafka de production est partagé entre les projets Yowyob. |
| T3 | `kafka-clients` est **forcé en 3.9.1**. | Reactor Kafka 1.3 est compilé contre la 3.x ; Spring Boot 4 impose la 4.x. |
| T4 | **Dépendances ajoutées**, chacune justifiée : `spring-boot-starter-liquibase` (sans lui, aucune migration ne s'exécute), `spring-boot-starter-security-oauth2-resource-server` (RS256/JWKS, `@PreAuthorize`), `spring-boot-starter-data-redis-reactive` (Lettuce), `reactor-kafka`, `resilience4j-circuitbreaker` et `resilience4j-reactor`, `metadata-extractor`, Testcontainers, WireMock. | Prompt 1. |
| T5 | La **purge EXIF est sans perte** : les segments APP1 à APP15 et COM (JPEG) et les chunks texte et EXIF (PNG) sont retirés, puis metadata-extractor vérifie le résultat. Seuls JPEG et PNG sont acceptés. | metadata-extractor sait lire les métadonnées mais pas les retirer ; une recompression dégraderait les photos. Limite : l'orientation EXIF est perdue. |
| T6 | Un **Maven Wrapper** (`./mvnw`) est ajouté. Le plugin Spring Boot reçoit l'exécution **`repackage`**. | Le pack utilise `./mvnw`. Sans `repackage`, le jar n'était pas exécutable et le `Dockerfile` généré échouait (« no main manifest attribute »). |
| T7 | **Corrections du gabarit**, hors clients Kernel :<br>• `.dockerignore`, pour que `.env` et ses secrets n'entrent pas dans l'image ;<br>• healthcheck de production `$$POSTGRES_USER`, que Compose vidait ;<br>• ports publiés réglables (`DB_PUBLISHED_PORT`) ;<br>• `.env.example` aligné sur une exécution locale ;<br>• `SWAGGER_SERVER_URL` et `LIQUIBASE_ENABLED` enfin pris en compte. | Défauts du gabarit devstarter 0.1.0, relevés pendant la vérification. |
| T8 | `spring.config.import: optional:file:.env[.properties]` : `mvn spring-boot:run` lit le `.env` local. | Sinon il fallait exporter chaque variable à la main. |
| T9 | Une même image peut tenir **plusieurs rôles** (`HH_SCHEDULERS_ENABLED`, `HH_KAFKA_CONSUMERS_ENABLED`), au lieu de trois programmes distincts. | Le diagramme de déploiement sépare API, ordonnanceurs et consommateurs ; la plateforme Yowyob déploie un seul conteneur. |
| T10 | Les **tests d'intégration** (`*IT`) tournent avec `mvn test` et se désactivent sans Docker. | Prompt 21. |

## 6. En dehors de hh-platform-api

| # | Décision | Pourquoi |
|---|---|---|
| X1 | Le backend Node est **débranché sans être supprimé** : `npm run dev` lance le site et relaie `/api` vers `localhost:8080` ; `npm run dev:ancien-backend` relance l'ancien couple pour comparaison. Sur Vercel, `/api/*` est relayé vers `hh.yowyob.com/hh-platform-api`, et `.vercelignore` exclut `api/` et `backend/`. | Demande explicite. |
| X2 | Le **frontend n'est pas rebranché** : il appelle encore les routes de l'ancien backend. | Hors du pack de prompts. C'est le prochain chantier. |

## 7. Points ouverts (côté Yowyob)

- **Tenant réel** : `KERNEL_TENANT_ID` vaut encore `1111…`. Comme l'API refuse un jeton d'un autre tenant (`HH_ENFORCE_TENANT`), les vrais jetons seront refusés tant qu'il n'est pas renseigné.
- **ClientApplication** : la validation de ses droits (KYC, ORGANIZATION, SETTINGS, NOTIFICATION) est en attente, tout comme l'organisation « H&H Platform » (`hh.kernel.plateforme-organization-id`) pour notification-core.
- **Contrats Kernel à confirmer** sur l'OpenAPI (étape 5 de devstarter) :
  - le corps de `POST /api/settings/document-sequences` ;
  - la forme de `GET /api/settings/global` ;
  - le corps de `POST /api/notifications/deliveries`.
  Les adaptateurs ont un repli sûr en attendant.
- **Permissions** : `ANNOUNCE_MODERATE`, `LITIGE_RESOLVE` et `AUDIT_READ` sont à créer dans roles-core et à attribuer à l'administrateur H&H.
