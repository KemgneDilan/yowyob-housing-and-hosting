package com.yowyob.hh.domain.model;

import java.time.Instant;
import java.util.UUID;
import com.yowyob.hh.domain.enums.StatutBlocage;
import com.yowyob.hh.domain.enums.TypeBlocage;

/** Dates retirées à la réservation par l'hôte (UC14a) ou automatiquement après un séjour (UC14b). */
public record Blocage(UUID id, String reference, UUID hebergementId, Periode periode, TypeBlocage type,
        StatutBlocage statut, Instant createdAt, Instant termineeAt) {

    public static Blocage nouveau(UUID hebergementId, String reference, Periode periode, TypeBlocage type) {
        return new Blocage(UUID.randomUUID(), reference, hebergementId, periode, type, StatutBlocage.ACTIF,
                Instant.now(), null);
    }

    public boolean estActif() {
        return statut == StatutBlocage.ACTIF;
    }
}
