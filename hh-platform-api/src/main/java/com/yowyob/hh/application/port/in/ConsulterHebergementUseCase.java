package com.yowyob.hh.application.port.in;

import java.util.UUID;
import reactor.core.publisher.Mono;
import com.yowyob.hh.domain.model.Hebergement;

/** Détail complet d'un hébergement, pour son propriétaire. */
public interface ConsulterHebergementUseCase {
    Mono<Hebergement> getHebergement(UUID hebergementId, Acteur acteur);
}
