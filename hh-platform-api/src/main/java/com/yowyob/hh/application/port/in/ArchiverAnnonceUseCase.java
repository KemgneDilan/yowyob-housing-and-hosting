package com.yowyob.hh.application.port.in;

import java.util.UUID;
import reactor.core.publisher.Mono;
import com.yowyob.hh.domain.model.Annonce;

/** UC11 — Archiver une annonce (plus de nouvelle demande ; les réservations confirmées sont honorées). */
public interface ArchiverAnnonceUseCase {
    Mono<Annonce> archiver(UUID annonceId, Acteur acteur);
}
