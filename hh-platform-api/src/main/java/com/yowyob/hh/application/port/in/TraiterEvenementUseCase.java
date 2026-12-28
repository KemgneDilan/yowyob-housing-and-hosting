package com.yowyob.hh.application.port.in;

import reactor.core.publisher.Mono;
import com.yowyob.hh.domain.event.EvenementDomaine;

/** Réaction aux événements métier (consommateurs Kafka) : notifications (UC7). */
public interface TraiterEvenementUseCase {
    Mono<Void> traiter(EvenementDomaine evenement);
}
