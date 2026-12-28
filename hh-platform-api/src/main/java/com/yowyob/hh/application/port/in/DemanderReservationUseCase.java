package com.yowyob.hh.application.port.in;

import reactor.core.publisher.Mono;

/** UC4 — Demander une réservation (idempotente, atomique, sans chevauchement). */
public interface DemanderReservationUseCase {
    Mono<ReservationDemandee> demander(DemandeReservation demande, Acteur acteur);
}
