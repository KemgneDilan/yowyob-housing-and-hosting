package com.yowyob.hh.application.port.in;

import java.util.Set;
import java.util.UUID;

/**
 * Utilisateur authentifié, tel que le JWT du Kernel le décrit : userId (sub), actorId (claim
 * actorId/actor, sinon sub) et nom affichable (claim principal). Son éventuel profil hôte
 * (BusinessActor) n'est pas dans le jeton : il est résolu auprès d'actor-core à la demande.
 */
public record Acteur(UUID userId, UUID actorId, String nom, Set<String> autorites) {
    public Acteur {
        autorites = autorites == null ? Set.of() : Set.copyOf(autorites);
    }
}
