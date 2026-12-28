package com.yowyob.hh.application.service;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.in.Acteur;
import com.yowyob.hh.application.port.in.ConfigurerContributionsUseCase;
import com.yowyob.hh.application.port.out.AnnonceRepositoryPort;
import com.yowyob.hh.application.port.out.ContributionRepositoryPort;
import com.yowyob.hh.application.port.out.EventPublisher;
import com.yowyob.hh.application.port.out.TransactionOperator;
import com.yowyob.hh.domain.enums.StatutAnnonce;
import com.yowyob.hh.domain.event.EvenementDomaine;
import com.yowyob.hh.domain.event.TypeEvenement;
import com.yowyob.hh.domain.exception.ConflictException;
import com.yowyob.hh.domain.exception.ForbiddenException;
import com.yowyob.hh.domain.exception.NotFoundException;
import com.yowyob.hh.domain.model.RegleContribution;

/** UC13 — Règles de contribution d'une annonce, remplacées en bloc dans une transaction. */
@Service
public class ContributionService implements ConfigurerContributionsUseCase {

    private final AnnonceRepositoryPort annonces;
    private final ContributionRepositoryPort contributions;
    private final BusinessActorResolver businessActors;
    private final TransactionOperator tx;
    private final EventPublisher events;

    public ContributionService(AnnonceRepositoryPort annonces, ContributionRepositoryPort contributions,
            BusinessActorResolver businessActors, TransactionOperator tx, EventPublisher events) {
        this.annonces = annonces;
        this.contributions = contributions;
        this.businessActors = businessActors;
        this.tx = tx;
        this.events = events;
    }

    @Override
    public Flux<RegleContribution> configurer(UUID annonceId, List<NouvelleRegle> regles, Acteur acteur) {
        return businessActors.hebergeur(acteur)
                .flatMap(ba -> annonces.findById(annonceId)
                        .switchIfEmpty(Mono.error(new NotFoundException("Annonce introuvable")))
                        .flatMap(a -> !a.appartientA(ba)
                                ? Mono.error(new ForbiddenException("Cette annonce n'est pas la vôtre."))
                                : a.statut() == StatutAnnonce.ARCHIVEE
                                        ? Mono.error(new ConflictException("Une annonce archivée ne se modifie plus."))
                                        : Mono.just(a)))
                .flatMapMany(a -> {
                    // Validation par le domaine avant toute écriture.
                    List<RegleContribution> nouvelles = (regles == null ? List.<NouvelleRegle>of() : regles).stream()
                            .map(r -> new RegleContribution(UUID.randomUUID(), annonceId, r.type(), r.montantParNuit(),
                                    r.debut(), r.fin(), r.priorite()))
                            .toList();
                    return tx.transactional(contributions.deleteByAnnonceId(annonceId)
                                    .thenMany(contributions.saveAll(nouvelles)).collectList())
                            .flatMapMany(enregistrees -> events.publish(EvenementDomaine.de(
                                            TypeEvenement.ContributionReglesConfigurees, annonceId, annonceId,
                                            Map.of("annonceId", annonceId.toString(),
                                                    "proprietaireBaId", a.proprietaireBaId().toString(),
                                                    "nombreRegles", enregistrees.size())))
                                    .thenMany(Flux.fromIterable(enregistrees)));
                });
    }
}
