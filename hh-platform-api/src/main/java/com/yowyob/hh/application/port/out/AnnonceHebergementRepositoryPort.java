package com.yowyob.hh.application.port.out;

import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Liaison annonce ↔ hébergement (n-n dans le modèle ; une seule par annonce en V0). */
public interface AnnonceHebergementRepositoryPort {
    Mono<Void> save(UUID annonceId, UUID hebergementId);

    Flux<UUID> findHebergementIdsByAnnonceId(UUID annonceId);

    Flux<UUID> findAnnonceIdsByHebergementId(UUID hebergementId);

    Mono<Void> deleteByAnnonceId(UUID annonceId);

    Mono<Void> deleteByHebergementId(UUID hebergementId);
}
