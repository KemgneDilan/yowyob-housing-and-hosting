package com.yowyob.hh.application.port.in;

import reactor.core.publisher.Mono;

/** UC1 — Rechercher un hébergement disponible. */
public interface RechercherUseCase {
    Mono<ResultatRecherche> rechercher(RechercheQuery query);
}
