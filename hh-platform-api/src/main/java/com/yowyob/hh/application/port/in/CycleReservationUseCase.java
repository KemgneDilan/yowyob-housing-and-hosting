package com.yowyob.hh.application.port.in;

import reactor.core.publisher.Mono;

/** UC17 / UC18 — Traitements par lots de l'horloge (expiration, fin de séjour). */
public interface CycleReservationUseCase {
    /** Expire un lot de demandes échues ; renvoie leur nombre (0 = plus rien à traiter). */
    Mono<Integer> expirerLot(int taille);

    /** Termine un lot de séjours dont le départ est atteint ; renvoie leur nombre. */
    Mono<Integer> completerLot(int taille);
}
