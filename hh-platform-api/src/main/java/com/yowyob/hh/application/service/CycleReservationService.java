package com.yowyob.hh.application.service;

import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.in.CycleReservationUseCase;
import com.yowyob.hh.application.port.out.EventPublisher;
import com.yowyob.hh.application.port.out.ReservationRepositoryPort;
import com.yowyob.hh.domain.event.TypeEvenement;

/**
 * UC17 / UC18 — Lots de l'horloge. Chaque lot est une seule instruction SQL (sélection FOR UPDATE
 * SKIP LOCKED + mise à jour) : sûre avec plusieurs répliques, et une acceptation concurrente
 * (UPDATE … WHERE date_limite > NOW()) ne peut pas l'emporter sur une expiration, ni l'inverse.
 * Un événement par réservation, publié après la mise à jour.
 */
@Service
public class CycleReservationService implements CycleReservationUseCase {

    private final ReservationRepositoryPort reservations;
    private final EventPublisher events;
    private final ReglesPlateforme regles;

    public CycleReservationService(ReservationRepositoryPort reservations, EventPublisher events,
            ReglesPlateforme regles) {
        this.reservations = reservations;
        this.events = events;
        this.regles = regles;
    }

    @Override
    public Mono<Integer> expirerLot(int taille) {
        return reservations.expireBatch(taille)
                .concatMap(e -> events.publish(Evenements.reservation(TypeEvenement.ReservationExpired,
                        e.reservation(), e.proprietaireBaId(), null)).thenReturn(1))
                .count().map(Long::intValue);
    }

    @Override
    public Mono<Integer> completerLot(int taille) {
        return reservations.completeBatch(taille, regles.aujourdhui())
                .concatMap(e -> events.publish(Evenements.reservation(TypeEvenement.ReservationTerminee,
                        e.reservation(), e.proprietaireBaId(), null)).thenReturn(1))
                .count().map(Long::intValue);
    }
}
