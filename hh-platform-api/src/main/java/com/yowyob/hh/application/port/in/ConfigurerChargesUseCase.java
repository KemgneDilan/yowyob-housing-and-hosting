package com.yowyob.hh.application.port.in;

import java.util.UUID;
import reactor.core.publisher.Mono;
import com.yowyob.hh.domain.model.Charges;
import com.yowyob.hh.domain.model.Hebergement;

/** UC13 — Charges d'un hébergement ; la contribution de base est recalculée. */
public interface ConfigurerChargesUseCase {
    Mono<Hebergement> configurerCharges(UUID hebergementId, Charges charges, Acteur acteur);
}
