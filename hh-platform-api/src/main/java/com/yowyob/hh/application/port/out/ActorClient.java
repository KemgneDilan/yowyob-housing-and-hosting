package com.yowyob.hh.application.port.out;

import java.util.UUID;
import reactor.core.publisher.Mono;

/**
 * actor-core (RT-Comops). Les appels portent le jeton de l'utilisateur courant : le Kernel répond
 * pour « moi », d'où l'absence de lecture d'un BusinessActor arbitraire par identifiant.
 */
public interface ActorClient {
    /** {@code GET /api/actors/me} : vide si l'utilisateur n'a pas encore de profil BusinessActor. */
    Mono<BusinessActorInfo> getMyBusinessActor();

    /** Vérifie que {@code businessActorId} est bien le profil de l'utilisateur courant. */
    Mono<BusinessActorInfo> getBusinessActor(UUID businessActorId);

    /** {@code POST /api/actors/onboarding} : crée le profil (à faire approuver par l'administration). */
    Mono<BusinessActorInfo> creerBusinessActor(NouveauBusinessActor demande);

    record NouveauBusinessActor(String nom, String businessId) {
    }
}
