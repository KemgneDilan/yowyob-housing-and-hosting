package com.yowyob.hh.adapter.in.web.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import com.yowyob.hh.domain.model.Reservation;

/** Toujours : participation, nature (PARTAGE_DE_FRAIS) et mention légale (ARCHITECTURE_CONTRACT §3). */
public record ReservationResponse(UUID reservationId, String reference, UUID hebergementId, UUID annonceId,
        String statut, LocalDate dateArrivee, LocalDate dateDepart, int nbPersonnes, BigDecimal participation,
        String nature, String mentionLegale, Instant dateLimite, String motifAnnulation, Instant createdAt) {

    public static ReservationResponse from(Reservation r) {
        return new ReservationResponse(r.id(), r.reference(), r.hebergementId(), r.annonceId(), r.statut().name(),
                r.periode().arrivee(), r.periode().depart(), r.nbPersonnes(), r.participation(), r.nature(),
                r.mentionLegale(), r.dateLimite(), r.motifAnnulation(), r.createdAt());
    }
}
