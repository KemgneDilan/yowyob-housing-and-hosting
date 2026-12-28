package com.yowyob.hh.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import com.yowyob.hh.domain.enums.StatutReservation;

/**
 * Demande puis séjour d'un invité sur un hébergement. Vocabulaire juridique imposé : une
 * {@code participation} aux charges, de nature {@value #NATURE} — jamais un paiement.
 */
public record Reservation(UUID id, String reference, UUID hebergementId, UUID annonceId, UUID inviteActorId,
        Periode periode, int nbPersonnes, StatutReservation statut, Instant dateLimite, BigDecimal participation,
        String nature, String mentionLegale, String motifAnnulation, String idempotencyKey, Instant createdAt,
        Instant updatedAt) {

    public static final String NATURE = "PARTAGE_DE_FRAIS";
    public static final String MENTION_LEGALE = "Participation aux charges du logement";

    public Reservation {
        nature = nature == null ? NATURE : nature;
        mentionLegale = mentionLegale == null ? MENTION_LEGALE : mentionLegale;
    }

    /** UC4 : nouvelle demande, en attente de réponse jusqu'à {@code dateLimite} (RG-06). */
    public static Reservation demande(UUID hebergementId, UUID annonceId, UUID inviteActorId, String reference,
            Periode periode, int nbPersonnes, Instant dateLimite, BigDecimal participation, String idempotencyKey) {
        Instant now = Instant.now();
        return new Reservation(UUID.randomUUID(), reference, hebergementId, annonceId, inviteActorId, periode,
                nbPersonnes, StatutReservation.EN_ATTENTE, dateLimite, participation, NATURE, MENTION_LEGALE,
                null, idempotencyKey, now, now);
    }

    public boolean appartientA(UUID actorId) {
        return actorId != null && actorId.equals(inviteActorId);
    }
}
