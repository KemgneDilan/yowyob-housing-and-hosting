package com.yowyob.hh.application.port.in;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import reactor.core.publisher.Mono;
import com.yowyob.hh.domain.model.Equipement;
import com.yowyob.hh.domain.model.Hebergement;

/** UC23 — Modifier un hébergement (une baisse de capacité est vérifiée contre les réservations futures). */
public interface ModifierHebergementUseCase {
    Mono<Hebergement> modifier(UUID hebergementId, MiseAJourHebergement miseAJour, Acteur acteur);

    /** Champs facultatifs : null = inchangé. */
    record MiseAJourHebergement(Integer capaciteMax, List<Equipement> equipements, UUID adresseId, String ville,
            String quartier, String pointRepere, Double latitude, Double longitude, BigDecimal chargesEau,
            BigDecimal chargesElectricite, BigDecimal chargesInternet, BigDecimal chargesMenage,
            Integer nuitsOuvrables) {
    }
}
