package com.yowyob.hh.application.port.in;

import java.time.LocalDate;
import java.util.UUID;
import reactor.core.publisher.Mono;

/** UC2 — Fiche d'une annonce publiée (participation estimée si des dates sont fournies). */
public interface ConsulterFicheAnnonceUseCase {
    Mono<FicheAnnonce> fiche(UUID annonceId, LocalDate arrivee, LocalDate depart);
}
