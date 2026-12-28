package com.yowyob.hh.application.port.in;

import java.util.UUID;
import reactor.core.publisher.Mono;
import com.yowyob.hh.domain.model.Annonce;

/** UC12 — Masquer / republier une annonce publiée. */
public interface MasquerAnnonceUseCase {
    Mono<Annonce> masquer(UUID annonceId, Acteur acteur);

    Mono<Annonce> republier(UUID annonceId, Acteur acteur);
}
