package com.yowyob.hh.application.port.in;

import reactor.core.publisher.Flux;
import com.yowyob.hh.domain.enums.StatutReservation;
import com.yowyob.hh.domain.model.Reservation;

/** UC6 — Réservations de l'invité, les plus récentes d'abord. */
public interface MesReservationsUseCase {
    Flux<Reservation> mes(Acteur acteur, StatutReservation filtre);
}
