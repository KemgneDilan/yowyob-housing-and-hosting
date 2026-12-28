package com.yowyob.hh.application.port.in;

import java.util.UUID;
import reactor.core.publisher.Mono;
import com.yowyob.hh.domain.model.Reservation;

/** UC5 — Annulation par l'invité, avant l'arrivée. */
public interface AnnulerReservationUseCase {
    Mono<Reservation> annuler(UUID reservationId, Acteur acteur);
}
