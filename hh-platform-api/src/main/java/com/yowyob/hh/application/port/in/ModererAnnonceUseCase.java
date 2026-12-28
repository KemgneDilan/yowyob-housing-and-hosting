package com.yowyob.hh.application.port.in;

import java.util.UUID;
import reactor.core.publisher.Mono;
import com.yowyob.hh.domain.model.Annonce;

/** UC15 — Modération des annonces par l'administrateur H&H. */
public interface ModererAnnonceUseCase {
    Mono<Annonce> valider(UUID annonceId, Acteur admin);

    Mono<Annonce> rejeter(UUID annonceId, String motif, Acteur admin);

    Mono<Annonce> suspendre(UUID annonceId, String motif, Acteur admin);
}
