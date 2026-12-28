package com.yowyob.hh.application.port.out;

import java.util.UUID;
import reactor.core.publisher.Mono;

/** Envoi d'un SMS à un acteur, relayé par notification-core. */
public interface SmsService {
    Mono<Void> envoyer(UUID destinataireId, String corps);
}
