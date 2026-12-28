package com.yowyob.hh.application.port.in;

import java.util.UUID;
import reactor.core.publisher.Mono;
import com.yowyob.hh.domain.model.Hebergement;

/** UC24 — Retrait (suppression logique) d'un hébergement sans réservation à venir. */
public interface RetirerHebergementUseCase {
    Mono<Hebergement> retirer(UUID hebergementId, Acteur acteur);
}
