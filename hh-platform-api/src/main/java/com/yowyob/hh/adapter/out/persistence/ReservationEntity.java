package com.yowyob.hh.adapter.out.persistence;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Ligne de la table reservation. Le séjour est stocké en dates ; la colonne DATERANGE {@code sejour}
 * (contrainte EXCLUDE) est générée par la base à partir d'elles.
 */
@Table("reservation")
public record ReservationEntity(@Id UUID id, String reference, UUID hebergementId, UUID annonceId,
        UUID inviteActorId, LocalDate dateArrivee, LocalDate dateDepart, Integer nbPersonnes, String statut,
        Instant dateLimite, BigDecimal participation, String nature, String mentionLegale, String motifAnnulation,
        String idempotencyKey, Instant createdAt, Instant updatedAt) {
}
