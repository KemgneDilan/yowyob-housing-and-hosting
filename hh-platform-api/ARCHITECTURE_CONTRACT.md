# ARCHITECTURE_CONTRACT.md — H&H Platform

## 1. Vision multi-services
H&H Platform hébergera plusieurs services d'hébergement autour de la même problématique :
mise en relation hébergeur/hébergé sur une ressource limitée dans le temps, sans conflit.
- V0 (MVP actuel) : Maisons d'hôtes + Chambres d'hôtes → À CODER
- V1 (future) : Hôtels multi-chambres → NE PAS CODER, mais extensibilité requise
- V2+ : autres formes → NON PLANIFIÉ

## 2. Règle d'extensibilité (ABSOLUE)
Tout code V0 doit être compatible avec l'ajout V1 (Hôtels) SANS refonte.
Test mental avant chaque classe : "Si j'ajoute ChambreHotel demain, ce code compile-t-il ?"
- `Hebergement` est ABSTRAIT
- `MaisonEntiere` et `ChambreHotes` héritent
- `Reservation.hebergementId` cible `Hebergement` (pas `MaisonEntiere`)
- Ne PAS créer `EtablissementHotel` ni `ChambreHotel` (V1)

## 3. Vocabulaire imposé (juridique)
- ✅ "Contribution" (jamais "Prix" ou "Tarif")
- ✅ "participation" (jamais "Paiement" ou "Montant total")
- ✅ "Hebergement" (jamais "Bien" ou "Produit")
- ✅ Dans tout DTO de réservation : `participation`, `nature: "PARTAGE_DE_FRAIS"`,
     `mentionLegale: "Participation aux charges du logement"`

## 4. Architecture technique non-bloquante
- Spring WebFlux + Project Reactor (aucun `.block()`, aucun `Thread.sleep()`)
- R2DBC pour PostgreSQL (pas JPA)
- Lettuce pour Redis (pas Jedis)
- Reactor Kafka (`KafkaReceiver`, pas `@KafkaListener`)
- `TransactionalOperator` (pas `@Transactional`)
- `DataBuffer` pour multipart (pas `byte[]`)
- `Schedulers.boundedElastic()` pour opérations CPU-bound (purge EXIF)

## 5. Modules RT-Comops consommés (NE PAS RÉÉCRIRE)
- HTTP (WebClient) : actor, file, administration, settings
- Transitif (JWT) : auth, roles
- Header : kernel (X-Tenant-Id)
- Library (Maven) : common (addresses)

## 6. Invariants critiques
- I1 : EXCLUDE GIST sur `reservation.sejour` + `blocage.periode` + 2 triggers cross-check
- I4 : expiration 24h via `ExpirationScheduler`
- I6 : purge EXIF obligatoire (CHECK `exif_purged = TRUE` avant publication)
- I8 : idempotence Redis SETNX + UNIQUE key

## 7. INTERDICTIONS
- ❌ Réécrire un client RT-Comops
- ❌ Créer EtablissementHotel / ChambreHotel (V1)
- ❌ Utiliser "prix" / "tarif" dans le code
- ❌ Appels bloquants (.block(), Thread.sleep())
- ❌ Ajouter des dépendances sans justification
