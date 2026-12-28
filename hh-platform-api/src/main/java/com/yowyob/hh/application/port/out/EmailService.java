package com.yowyob.hh.application.port.out;

import java.util.UUID;
import reactor.core.publisher.Mono;

/** Envoi d'un e-mail à un acteur, relayé par notification-core. */
public interface EmailService {
    Mono<Void> envoyer(UUID destinataireId, String sujet, String corps);
}
