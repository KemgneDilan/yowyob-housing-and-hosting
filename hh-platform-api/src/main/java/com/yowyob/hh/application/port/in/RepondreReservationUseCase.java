package com.yowyob.hh.application.port.in;

import java.util.UUID;
import reactor.core.publisher.Mono;
import com.yowyob.hh.domain.model.Reservation;

/** UC8 — Accepter ou refuser une demande (hôte propriétaire, BusinessActor validé). */
public interface RepondreReservationUseCase {
    Mono<Reservation> accepter(UUID reservationId, Acteur acteur);

    Mono<Reservation> refuser(UUID reservationId, String motif, Acteur acteur);
}
