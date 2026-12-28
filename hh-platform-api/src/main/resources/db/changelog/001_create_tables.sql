--liquibase formatted sql

-- =====================================================================================
-- H&H Platform — schéma V0 (Maisons d'hôtes + Chambres d'hôtes), extensible V1 (Hôtels).
-- Écarts au DDL du pack de prompts (voir docs/DECISIONS.md) :
--   * les intervalles (sejour, periode) et le point GPS sont des colonnes GÉNÉRÉES à partir de
--     colonnes simples (dates, latitude/longitude) : R2DBC ne sait ni lire ni écrire DATERANGE et
--     GEOGRAPHY, l'application ne manipule donc que des LocalDate et des double ;
--   * colonnes ajoutées : reference (séquences settings-core), localisation lisible (ville,
--     quartier, point de repère), nb_personnes et idempotency_key (réservation), motif_moderation
--     (annonce), event_id (notification, pour l'idempotence des consommateurs Kafka).
-- =====================================================================================

--changeset hh:001-extensions
CREATE EXTENSION IF NOT EXISTS postgis;
CREATE EXTENSION IF NOT EXISTS btree_gist;

--changeset hh:002-hebergement
CREATE TABLE hebergement (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reference           TEXT UNIQUE,
    proprietaire_ba_id  UUID NOT NULL,
    type                TEXT NOT NULL CHECK (type IN ('MAISON_ENTIERE','CHAMBRE_HOTES','CHAMBRE_HOTEL')),
    capacite_max        INT NOT NULL CHECK (capacite_max > 0),
    adresse_id          UUID,
    ville               TEXT,
    quartier            TEXT,
    point_repere        TEXT,
    latitude            DOUBLE PRECISION CHECK (latitude BETWEEN -90 AND 90),
    longitude           DOUBLE PRECISION CHECK (longitude BETWEEN -180 AND 180),
    localisation_gps    GEOGRAPHY(Point, 4326) GENERATED ALWAYS AS (
                            CASE WHEN latitude IS NOT NULL AND longitude IS NOT NULL
                                 THEN ST_SetSRID(ST_MakePoint(longitude, latitude), 4326)::geography END
                        ) STORED,
    equipements         JSONB NOT NULL DEFAULT '[]'::jsonb,
    charges_eau         NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (charges_eau >= 0),
    charges_electricite NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (charges_electricite >= 0),
    charges_internet    NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (charges_internet >= 0),
    charges_menage      NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (charges_menage >= 0),
    nuits_ouvrables     INT NOT NULL DEFAULT 30 CHECK (nuits_ouvrables > 0),
    contribution_base   NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (contribution_base >= 0),
    statut              TEXT NOT NULL DEFAULT 'ACTIF' CHECK (statut IN ('ACTIF','RETIRE','ARCHIVE')),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_heb_prop ON hebergement(proprietaire_ba_id);
CREATE INDEX idx_heb_gps ON hebergement USING gist(localisation_gps);
CREATE INDEX idx_heb_statut ON hebergement(statut) WHERE statut = 'ACTIF';
CREATE INDEX idx_heb_ville ON hebergement(lower(ville));

--changeset hh:003-annonce
CREATE TABLE annonce (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reference           TEXT UNIQUE,
    proprietaire_ba_id  UUID NOT NULL,
    titre               TEXT NOT NULL,
    description         TEXT,
    statut              TEXT NOT NULL CHECK (statut IN ('BROUILLON','SOUMISE','PUBLIEE','REJETEE','SUSPENDUE','MASQUEE','ARCHIVEE')),
    exif_purged         BOOLEAN NOT NULL DEFAULT FALSE,
    photo_refs          JSONB NOT NULL DEFAULT '[]'::jsonb,
    regles_de_vie       JSONB NOT NULL DEFAULT '[]'::jsonb,
    motif_moderation    TEXT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
-- I6 : aucune annonce soumise ou publiée sans purge EXIF de ses photos.
ALTER TABLE annonce ADD CONSTRAINT chk_exif CHECK (statut NOT IN ('SOUMISE','PUBLIEE') OR exif_purged = TRUE);
CREATE INDEX idx_ann_statut ON annonce(statut) WHERE statut = 'PUBLIEE';
CREATE INDEX idx_ann_prop ON annonce(proprietaire_ba_id);

--changeset hh:004-annonce-hebergement
CREATE TABLE annonce_hebergement (
    annonce_id          UUID NOT NULL REFERENCES annonce(id) ON DELETE CASCADE,
    hebergement_id      UUID NOT NULL REFERENCES hebergement(id) ON DELETE CASCADE,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (annonce_id, hebergement_id)
);
-- V0 : une annonce = un hébergement. À lever en V1 (une annonce hôtelière regroupe des chambres).
CREATE UNIQUE INDEX idx_annonce_unique_heb ON annonce_hebergement(annonce_id);
CREATE INDEX idx_ah_heb ON annonce_hebergement(hebergement_id);

--changeset hh:005-regle-contribution
CREATE TABLE regle_contribution (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    annonce_id          UUID NOT NULL REFERENCES annonce(id) ON DELETE CASCADE,
    type                TEXT NOT NULL CHECK (type IN ('BASE','SAISON','LONG_SEJOUR','PROMO')),
    montant_par_nuit    NUMERIC(14,2) NOT NULL CHECK (montant_par_nuit >= 0),
    debut               DATE,
    fin                 DATE,
    priorite            INT NOT NULL DEFAULT 0,
    CHECK (debut IS NULL OR fin IS NULL OR debut <= fin)
);
CREATE INDEX idx_contrib_annonce ON regle_contribution(annonce_id);

--changeset hh:006-blocage
CREATE TABLE blocage (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reference           TEXT UNIQUE,
    hebergement_id      UUID NOT NULL REFERENCES hebergement(id),
    date_debut          DATE NOT NULL,
    date_fin            DATE NOT NULL,
    periode             DATERANGE GENERATED ALWAYS AS (daterange(date_debut, date_fin, '[)')) STORED,
    type                TEXT NOT NULL CHECK (type IN ('MAINTENANCE','USAGE_PERSONNEL')),
    statut              TEXT NOT NULL DEFAULT 'ACTIF' CHECK (statut IN ('ACTIF','TERMINE')),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    terminee_at         TIMESTAMPTZ,
    CHECK (date_fin > date_debut)
);
ALTER TABLE blocage ADD CONSTRAINT no_overlap_bloc
    EXCLUDE USING gist (hebergement_id WITH =, periode WITH &&)
    WHERE (statut = 'ACTIF');
CREATE INDEX idx_bloc_heb ON blocage(hebergement_id);

--changeset hh:007-reservation
CREATE TABLE reservation (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reference           TEXT UNIQUE,
    hebergement_id      UUID NOT NULL REFERENCES hebergement(id),
    annonce_id          UUID REFERENCES annonce(id),
    invite_actor_id     UUID NOT NULL,
    date_arrivee        DATE NOT NULL,
    date_depart         DATE NOT NULL,
    sejour              DATERANGE GENERATED ALWAYS AS (daterange(date_arrivee, date_depart, '[)')) STORED,
    nb_personnes        INT NOT NULL CHECK (nb_personnes > 0),
    statut              TEXT NOT NULL CHECK (statut IN ('EN_ATTENTE','CONFIRMEE','REFUSEE','EXPIREE','ANNULEE_INVITE','ANNULEE_HOTE','TERMINEE')),
    date_limite         TIMESTAMPTZ,
    participation       NUMERIC(14,2) NOT NULL CHECK (participation >= 0),
    nature              TEXT NOT NULL DEFAULT 'PARTAGE_DE_FRAIS',
    mention_legale      TEXT NOT NULL DEFAULT 'Participation aux charges du logement',
    motif_annulation    TEXT,
    idempotency_key     TEXT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CHECK (date_depart > date_arrivee),
    -- I8 (filet de sécurité derrière Redis) : une clé d'idempotence n'est utilisée qu'une fois par invité.
    CONSTRAINT uq_reservation_idempotency UNIQUE (invite_actor_id, idempotency_key)
);
-- I1 : jamais deux réservations actives qui se chevauchent sur un même hébergement.
ALTER TABLE reservation ADD CONSTRAINT no_overlap_res
    EXCLUDE USING gist (hebergement_id WITH =, sejour WITH &&)
    WHERE (statut IN ('EN_ATTENTE','CONFIRMEE','TERMINEE'));
CREATE INDEX idx_res_heb ON reservation(hebergement_id);
CREATE INDEX idx_res_invite ON reservation(invite_actor_id);
CREATE INDEX idx_res_statut ON reservation(statut) WHERE statut = 'EN_ATTENTE';
CREATE INDEX idx_res_date_limite ON reservation(date_limite) WHERE statut = 'EN_ATTENTE';
CREATE INDEX idx_res_annonce ON reservation(annonce_id) WHERE annonce_id IS NOT NULL;

-- I1 (suite) : contrôles croisés réservation <-> blocage. Les deux fonctions prennent d'abord un
-- verrou consultatif par hébergement : sans lui, une réservation et un blocage insérés au même
-- instant dans deux transactions ne se verraient pas et passeraient tous les deux.
-- Dans un trigger BEFORE, les colonnes générées ne sont pas encore calculées : on recalcule
-- l'intervalle à partir des dates. L'erreur porte le code 23P01 (exclusion_violation), comme la
-- contrainte EXCLUDE : l'API la traduit en 409.

--changeset hh:008-trigger-blocage splitStatements:false
CREATE OR REPLACE FUNCTION check_blocage_vs_reservation() RETURNS TRIGGER AS $$
BEGIN
    PERFORM pg_advisory_xact_lock(hashtext(NEW.hebergement_id::text));
    IF EXISTS (SELECT 1 FROM reservation WHERE hebergement_id = NEW.hebergement_id
        AND statut IN ('EN_ATTENTE','CONFIRMEE','TERMINEE')
        AND sejour && daterange(NEW.date_debut, NEW.date_fin, '[)')) THEN
        RAISE EXCEPTION 'Conflit : réservation existe sur cette période'
            USING ERRCODE = 'exclusion_violation', CONSTRAINT = 'trg_bloc_vs_res';
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

--changeset hh:009-trigger-blocage-attache
CREATE TRIGGER trg_bloc_vs_res BEFORE INSERT OR UPDATE ON blocage
    FOR EACH ROW WHEN (NEW.statut = 'ACTIF') EXECUTE FUNCTION check_blocage_vs_reservation();

--changeset hh:010-trigger-reservation splitStatements:false
CREATE OR REPLACE FUNCTION check_reservation_vs_blocage() RETURNS TRIGGER AS $$
BEGIN
    PERFORM pg_advisory_xact_lock(hashtext(NEW.hebergement_id::text));
    IF EXISTS (SELECT 1 FROM blocage WHERE hebergement_id = NEW.hebergement_id
        AND statut = 'ACTIF'
        AND periode && daterange(NEW.date_arrivee, NEW.date_depart, '[)')) THEN
        RAISE EXCEPTION 'Conflit : maintenance existe sur cette période'
            USING ERRCODE = 'exclusion_violation', CONSTRAINT = 'trg_res_vs_bloc';
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

--changeset hh:011-trigger-reservation-attache
CREATE TRIGGER trg_res_vs_bloc BEFORE INSERT OR UPDATE ON reservation
    FOR EACH ROW WHEN (NEW.statut IN ('EN_ATTENTE','CONFIRMEE','TERMINEE'))
    EXECUTE FUNCTION check_reservation_vs_blocage();

--changeset hh:012-notification
CREATE TABLE notification (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_id            UUID NOT NULL,
    message             TEXT NOT NULL,
    lu                  BOOLEAN NOT NULL DEFAULT FALSE,
    date_creation       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    event_id            UUID,
    -- Un événement Kafka relu (redélivrance) ne crée pas deux fois la même notification.
    CONSTRAINT uq_notification_event UNIQUE (event_id, actor_id)
);
CREATE INDEX idx_notif_actor ON notification(actor_id, lu);

--changeset hh:013-avis
-- AVIS (V1 — créée pour préparer ; aucun cas d'utilisation V0 ne l'alimente)
CREATE TABLE avis (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reservation_id      UUID NOT NULL UNIQUE REFERENCES reservation(id),
    note                INT NOT NULL CHECK (note BETWEEN 1 AND 5),
    commentaire         TEXT,
    publication         TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_avis_res ON avis(reservation_id);
