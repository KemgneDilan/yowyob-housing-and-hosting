package com.yowyob.hh.application.port.in;

import java.util.UUID;
import reactor.core.publisher.Mono;
import com.yowyob.hh.domain.model.Reservation;

/** UC16 — L'administrateur tranche un litige : annulation d'une réservation confirmée. */
public interface TrancherLitigeUseCase {
    Mono<Reservation> trancher(UUID reservationId, String motif, Acteur admin);
}
