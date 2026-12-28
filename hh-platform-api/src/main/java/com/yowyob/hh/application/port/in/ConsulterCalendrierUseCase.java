package com.yowyob.hh.application.port.in;

import java.time.YearMonth;
import java.util.UUID;
import reactor.core.publisher.Mono;

/** UC3 — Calendrier de disponibilité d'un hébergement, jour par jour, sur un mois. */
public interface ConsulterCalendrierUseCase {
    Mono<Calendrier> getCalendrier(UUID hebergementId, YearMonth mois);
}
