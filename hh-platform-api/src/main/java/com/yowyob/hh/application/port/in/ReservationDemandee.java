package com.yowyob.hh.application.port.in;

import com.yowyob.hh.domain.model.Reservation;

/** {@code rejouee} : la même clé d'idempotence avait déjà produit cette réservation. */
public record ReservationDemandee(Reservation reservation, boolean rejouee) {
}
