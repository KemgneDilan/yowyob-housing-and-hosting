package com.yowyob.hh.adapter.out.persistence;

import io.r2dbc.postgresql.codec.Json;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** Ligne de la table hebergement. localisation_gps (colonne générée) n'est jamais lue ni écrite ici. */
@Table("hebergement")
public record HebergementEntity(@Id UUID id, String reference, UUID proprietaireBaId, String type,
        Integer capaciteMax, UUID adresseId, String ville, String quartier, String pointRepere, Double latitude,
        Double longitude, Json equipements, BigDecimal chargesEau, BigDecimal chargesElectricite,
        BigDecimal chargesInternet, BigDecimal chargesMenage, Integer nuitsOuvrables, BigDecimal contributionBase,
        String statut, Instant createdAt, Instant updatedAt) {
}
