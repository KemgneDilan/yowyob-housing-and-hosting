package com.yowyob.hh.application.service;

import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.in.Acteur;
import com.yowyob.hh.application.port.in.ModererAnnonceUseCase;
import com.yowyob.hh.application.port.out.AdminClient;
import com.yowyob.hh.application.port.out.AnnonceRepositoryPort;
import com.yowyob.hh.application.port.out.Cache;
import com.yowyob.hh.application.port.out.EventPublisher;
import com.yowyob.hh.domain.enums.StatutAnnonce;
import com.yowyob.hh.domain.event.TypeEvenement;
import com.yowyob.hh.domain.exception.BusinessRuleException;
import com.yowyob.hh.domain.exception.ConflictException;
import com.yowyob.hh.domain.exception.NotFoundException;
import com.yowyob.hh.domain.exception.ServiceUnavailableException;
import com.yowyob.hh.domain.model.Annonce;

/**
 * UC15 — Modération par l'administrateur H&H. Chaque action est une transition conditionnelle
 * (WHERE statut) : rejouer une action déjà faite renvoie 409 sans effet de bord.
 * Valider la première annonce d'un hôte approuve aussi son BusinessActor dans administration-core
 * (RG-07 : la validation de l'hôte n'a lieu qu'une fois, et c'est le Kernel qui la porte).
 */
@Service
public class ModerationService implements ModererAnnonceUseCase {

    private static final Logger LOGGER = LoggerFactory.getLogger(ModerationService.class);

    private final AnnonceRepositoryPort annonces;
    private final AdminClient adminClient;
    private final EventPublisher events;
    private final Cache cache;

    public ModerationService(AnnonceRepositoryPort annonces, AdminClient adminClient, EventPublisher events,
            Cache cache) {
        this.annonces = annonces;
        this.adminClient = adminClient;
        this.events = events;
        this.cache = cache;
    }

    @Override
    public Mono<Annonce> valider(UUID annonceId, Acteur admin) {
        return annonces.findById(annonceId)
                .switchIfEmpty(Mono.error(new NotFoundException("Annonce introuvable")))
                .flatMap(a -> a.statut() != StatutAnnonce.SOUMISE
                        ? Mono.error(new ConflictException("Seule une annonce soumise peut être validée."))
                        : approuverHebergeur(a).then(annonces.updateStatut(annonceId,
                                List.of(StatutAnnonce.SOUMISE), StatutAnnonce.PUBLIEE)))
                .flatMap(n -> n == 1 ? annonces.findById(annonceId)
                        : Mono.error(new ConflictException("Cette annonce vient d'être modérée.")))
                .flatMap(a -> journaliser("valider", a, admin)
                        .then(events.publish(Evenements.annonce(TypeEvenement.AnnoncePubliee, a, null)))
                        .then(HebergementDashboardService.invalider(cache, a.proprietaireBaId()))
                        .thenReturn(a));
    }

    @Override
    public Mono<Annonce> rejeter(UUID annonceId, String motif, Acteur admin) {
        return motive(annonceId, motif, admin, List.of(StatutAnnonce.SOUMISE), StatutAnnonce.REJETEE,
                TypeEvenement.AnnonceRejetee, "Seule une annonce soumise peut être rejetée.");
    }

    @Override
    public Mono<Annonce> suspendre(UUID annonceId, String motif, Acteur admin) {
        return motive(annonceId, motif, admin, List.of(StatutAnnonce.PUBLIEE), StatutAnnonce.SUSPENDUE,
                TypeEvenement.AnnonceSuspendue, "Seule une annonce publiée peut être suspendue.");
    }

    private Mono<Annonce> motive(UUID annonceId, String motif, Acteur admin, List<StatutAnnonce> depuis,
            StatutAnnonce vers, TypeEvenement evenement, String refus) {
        if (motif == null || motif.isBlank()) {
            return Mono.error(new BusinessRuleException("Le motif est obligatoire."));
        }
        return annonces.findById(annonceId)
                .switchIfEmpty(Mono.error(new NotFoundException("Annonce introuvable")))
                .flatMap(a -> annonces.updateStatutWithMotif(annonceId, depuis, vers, motif.trim()))
                .flatMap(n -> n == 1 ? annonces.findById(annonceId) : Mono.error(new ConflictException(refus)))
                .flatMap(a -> journaliser(vers.name().toLowerCase(), a, admin)
                        .then(events.publish(Evenements.annonce(evenement, a, motif.trim())))
                        .then(HebergementDashboardService.invalider(cache, a.proprietaireBaId()))
                        .thenReturn(a));
    }

    /**
     * Approbation du BusinessActor de l'hôte. Une indisponibilité du Kernel bloque la validation
     * (503 : l'hôte ne pourrait pas répondre aux demandes) ; un refus métier du Kernel (profil déjà
     * approuvé, par exemple) n'est pas bloquant.
     */
    private Mono<Void> approuverHebergeur(Annonce a) {
        return adminClient.approuverBA(a.proprietaireBaId())
                .onErrorResume(e -> !(e instanceof ServiceUnavailableException), e -> {
                    LOGGER.info("Approbation du BusinessActor {} non appliquée par le Kernel : {}",
                            a.proprietaireBaId(), e.getMessage());
                    return Mono.empty();
                });
    }

    private static Mono<Void> journaliser(String action, Annonce a, Acteur admin) {
        return Mono.fromRunnable(() -> LOGGER.info("Modération : {} annonce {} par {}", action, a.id(),
                admin == null ? "?" : admin.userId()));
    }
}
