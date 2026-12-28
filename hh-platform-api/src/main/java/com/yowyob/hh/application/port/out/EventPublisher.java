package com.yowyob.hh.application.port.out;

import com.yowyob.hh.domain.event.EvenementDomaine;
import reactor.core.publisher.Mono;

public interface EventPublisher {
    /** Publie l'événement ; ne doit jamais faire échouer le traitement appelant (erreurs journalisées). */
    Mono<Void> publish(EvenementDomaine evenement);
}
