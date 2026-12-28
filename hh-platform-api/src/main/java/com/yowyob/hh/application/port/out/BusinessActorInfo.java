package com.yowyob.hh.application.port.out;

import java.util.UUID;

/** Profil BusinessActor de l'utilisateur, tel que actor-core le décrit (statut de gouvernance). */
public record BusinessActorInfo(UUID id, String governanceStatus, boolean actif) {
}
