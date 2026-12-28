package com.yowyob.hh.application.service;

import java.time.Duration;
import java.util.UUID;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.in.Acteur;
import com.yowyob.hh.application.port.out.ActorClient;
import com.yowyob.hh.application.port.out.BusinessActorInfo;
import com.yowyob.hh.application.port.out.Cache;
import com.yowyob.hh.config.HhProperties;
import com.yowyob.hh.domain.exception.ForbiddenException;

/**
 * Profil hôte (BusinessActor) de l'utilisateur courant. Le JWT du Kernel ne le porte pas : on le lit
 * dans actor-core ({@code GET /api/actors/me}) avec le jeton de l'utilisateur, puis on le garde
 * 5 minutes dans Redis pour ne pas interroger le Kernel à chaque action.
 */
@Component
public class BusinessActorResolver {

    private static final Duration TTL = Duration.ofMinutes(5);

    private final ActorClient actorClient;
    private final Cache cache;
    private final HhProperties.Kernel kernel;

    public BusinessActorResolver(ActorClient actorClient, Cache cache, HhProperties properties) {
        this.actorClient = actorClient;
        this.cache = cache;
        this.kernel = properties.kernel();
    }

    /** Profil de l'utilisateur, vide s'il n'en a pas. */
    public Mono<BusinessActorInfo> monBusinessActor(Acteur acteur) {
        String cle = cle(acteur);
        return cache.get(cle, BusinessActorInfo.class)
                .onErrorResume(e -> Mono.empty())
                .switchIfEmpty(Mono.defer(() -> actorClient.getMyBusinessActor()
                        .flatMap(ba -> cache.setex(cle, TTL, ba).onErrorReturn(false).thenReturn(ba))));
    }

    /** Identifiant BusinessActor exigé pour gérer des hébergements (RG-08) ; 403 s'il n'existe pas. */
    public Mono<UUID> hebergeur(Acteur acteur) {
        return monBusinessActor(acteur)
                .map(BusinessActorInfo::id)
                .switchIfEmpty(Mono.error(new ForbiddenException(
                        "Profil hébergeur (BusinessActor) requis : créez d'abord une annonce.")));
    }

    /**
     * BusinessActor validé par l'administration (statut de gouvernance accepté), exigé pour répondre
     * aux demandes (UC8) — vérifié auprès d'actor-core.
     */
    public Mono<UUID> hebergeurValide(Acteur acteur) {
        return hebergeur(acteur)
                .flatMap(actorClient::getBusinessActor)
                .filter(this::estValide)
                .map(BusinessActorInfo::id)
                .switchIfEmpty(Mono.error(new ForbiddenException(
                        "BusinessActor invalide ou pas encore validé par l'administration.")));
    }

    /** UC10 : profil existant, ou créé dans actor-core (il sera approuvé à la modération de l'annonce). */
    public Mono<UUID> hebergeurOuCreation(Acteur acteur) {
        return monBusinessActor(acteur)
                .switchIfEmpty(Mono.defer(() -> actorClient.creerBusinessActor(new ActorClient.NouveauBusinessActor(
                                acteur.nom() == null || acteur.nom().isBlank() ? "Hôte H&H" : acteur.nom(),
                                "HH-" + acteur.userId().toString().substring(0, 8).toUpperCase()))
                        .flatMap(ba -> cache.evict(cle(acteur)).onErrorResume(e -> Mono.empty()).thenReturn(ba))))
                .flatMap(ba -> estRefuse(ba)
                        ? Mono.<UUID>error(new ForbiddenException("Votre profil hébergeur a été refusé ou suspendu."))
                        : Mono.just(ba.id()));
    }

    public boolean estValide(BusinessActorInfo ba) {
        return ba.actif() && ba.governanceStatus() != null
                && kernel.businessActorValidStatuses().contains(ba.governanceStatus().toUpperCase());
    }

    private static boolean estRefuse(BusinessActorInfo ba) {
        String s = ba.governanceStatus() == null ? "" : ba.governanceStatus().toUpperCase();
        return s.equals("REJECTED") || s.equals("SUSPENDED") || s.equals("BANNED");
    }

    private static String cle(Acteur acteur) {
        return "ba:" + acteur.userId();
    }
}
