package com.yowyob.hh.application.port.out;

import java.util.Map;
import java.util.UUID;
import reactor.core.publisher.Mono;

/** administration-core (RT-Comops) : audit et gouvernance des BusinessActors. */
public interface AdminClient {
    /** Journal d'audit, renvoyé tel que le Kernel le produit (JSON). */
    Mono<String> consulterAudit(Map<String, String> filtres);

    /** Approuve le profil BusinessActor d'un hôte (RG-07 : validation unique par l'administration). */
    Mono<Void> approuverBA(UUID businessActorId);
}
