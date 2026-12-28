package com.yowyob.hh.adapter.common;

import java.util.Optional;
import java.util.UUID;
import reactor.util.context.Context;
import reactor.util.context.ContextView;

/**
 * Contexte d'un appel au Kernel, transporté dans le contexte Reactor (pas de ThreadLocal en
 * WebFlux) : posé par le filtre JWT pour une requête HTTP, ou par un adaptateur pour un traitement
 * de fond, puis lu par le WebClient Kernel pour ajouter {@code Authorization: Bearer} et
 * {@code X-Organization-Id}.
 */
public record KernelRequestContext(String bearerToken, UUID userId, UUID organizationId) {

    public static final String CLE = KernelRequestContext.class.getName();

    public static Context ecrire(Context context, KernelRequestContext valeur) {
        return context.put(CLE, valeur);
    }

    public static Optional<KernelRequestContext> lire(ContextView context) {
        return context.getOrEmpty(CLE);
    }

    /** Contexte d'organisation seule (traitements de fond, sans utilisateur). */
    public static KernelRequestContext organisation(UUID organizationId) {
        return new KernelRequestContext(null, null, organizationId);
    }
}
