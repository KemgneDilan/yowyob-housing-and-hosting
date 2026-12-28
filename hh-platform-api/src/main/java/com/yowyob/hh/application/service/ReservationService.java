package com.yowyob.hh.application.service;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.in.Acteur;
import com.yowyob.hh.application.port.in.AnnulerReservationUseCase;
import com.yowyob.hh.application.port.in.DemandeReservation;
import com.yowyob.hh.application.port.in.DemanderReservationUseCase;
import com.yowyob.hh.application.port.in.MesReservationsUseCase;
import com.yowyob.hh.application.port.in.RepondreReservationUseCase;
import com.yowyob.hh.application.port.in.ReservationDemandee;
import com.yowyob.hh.application.port.out.AnnonceHebergementRepositoryPort;
import com.yowyob.hh.application.port.out.AnnonceRepositoryPort;
import com.yowyob.hh.application.port.out.BusinessActorInfo;
import com.yowyob.hh.application.port.out.ContributionRepositoryPort;
import com.yowyob.hh.application.port.out.EventPublisher;
import com.yowyob.hh.application.port.out.HebergementRepositoryPort;
import com.yowyob.hh.application.port.out.ReservationRepositoryPort;
import com.yowyob.hh.domain.enums.StatutAnnonce;
import com.yowyob.hh.domain.enums.StatutReservation;
import com.yowyob.hh.domain.event.TypeEvenement;
import com.yowyob.hh.domain.exception.BusinessRuleException;
import com.yowyob.hh.domain.exception.ConflictException;
import com.yowyob.hh.domain.exception.ForbiddenException;
import com.yowyob.hh.domain.exception.IdempotencyKeyReusedException;
import com.yowyob.hh.domain.exception.NotFoundException;
import com.yowyob.hh.domain.model.Annonce;
import com.yowyob.hh.domain.model.Hebergement;
import com.yowyob.hh.domain.model.Periode;
import com.yowyob.hh.domain.model.Reservation;
import com.yowyob.hh.domain.service.ContributionFraisStrategy;

/**
 * Cycle de vie d'une réservation côté utilisateurs : UC4 (demander), UC8 (accepter / refuser), UC5
 * (annuler), UC6 (mes réservations). L'absence de chevauchement n'est PAS vérifiée ici par une
 * lecture préalable (sujette aux courses) : elle est garantie par la base (EXCLUDE + triggers, I1),
 * dont l'erreur est traduite en 409. Les événements sont publiés après validation de la transaction.
 */
@Service
public class ReservationService implements DemanderReservationUseCase, RepondreReservationUseCase,
        AnnulerReservationUseCase, MesReservationsUseCase {

    private final ReservationRepositoryPort reservations;
    private final HebergementRepositoryPort hebergements;
    private final AnnonceRepositoryPort annonces;
    private final AnnonceHebergementRepositoryPort liaisons;
    private final ContributionRepositoryPort contributions;
    private final BusinessActorResolver businessActors;
    private final IdempotencyService idempotency;
    private final EventPublisher events;
    private final ContributionFraisStrategy strategy;
    private final ReglesPlateforme regles;
    private final ReferenceService references;

    public ReservationService(ReservationRepositoryPort reservations, HebergementRepositoryPort hebergements,
            AnnonceRepositoryPort annonces, AnnonceHebergementRepositoryPort liaisons,
            ContributionRepositoryPort contributions, BusinessActorResolver businessActors,
            IdempotencyService idempotency, EventPublisher events, ContributionFraisStrategy strategy,
            ReglesPlateforme regles, ReferenceService references) {
        this.reservations = reservations;
        this.hebergements = hebergements;
        this.annonces = annonces;
        this.liaisons = liaisons;
        this.contributions = contributions;
        this.businessActors = businessActors;
        this.idempotency = idempotency;
        this.events = events;
        this.strategy = strategy;
        this.regles = regles;
        this.references = references;
    }

    // ------------------------------------------------------------------ UC4

    @Override
    public Mono<ReservationDemandee> demander(DemandeReservation demande, Acteur acteur) {
        if (demande.idempotencyKey() == null || demande.idempotencyKey().isBlank()) {
            return Mono.error(new BusinessRuleException("Une clé d'idempotence est obligatoire (en-tête Idempotency-Key)."));
        }
        String cle = "reservation:" + acteur.actorId() + ":" + demande.idempotencyKey();
        return idempotency.executeIdempotent(cle,
                        () -> creer(demande, acteur),
                        r -> r.id().toString(),
                        id -> reservations.findById(UUID.fromString(id)).flatMap(r -> memeDemande(r, demande)))
                .map(r -> new ReservationDemandee(r.valeur(), r.rejoue()))
                // Redis perdu mais clé déjà utilisée en base : on renvoie la réservation d'origine.
                .onErrorResume(IdempotencyKeyReusedException.class, e -> reservations
                        .findByIdempotencyKey(acteur.actorId(), demande.idempotencyKey())
                        .flatMap(r -> memeDemande(r, demande))
                        .map(r -> new ReservationDemandee(r, true))
                        .switchIfEmpty(Mono.error(e)))
                .flatMap(resultat -> resultat.rejouee()
                        ? Mono.just(resultat)
                        : hebergements.findById(resultat.reservation().hebergementId())
                                .flatMap(h -> events.publish(Evenements.reservation(TypeEvenement.ReservationCreated,
                                        resultat.reservation(), h.proprietaireBaId(), null)))
                                .thenReturn(resultat));
    }

    /**
     * Un rejeu n'est légitime que pour la même demande : une clé réutilisée avec un autre contenu
     * (autre hébergement, autres dates…) est une erreur du client, pas un rejeu (422).
     */
    private static Mono<Reservation> memeDemande(Reservation r, DemandeReservation d) {
        boolean identique = r.hebergementId().equals(d.hebergementId())
                && r.periode().arrivee().equals(d.dateArrivee()) && r.periode().depart().equals(d.dateDepart())
                && r.nbPersonnes() == d.nbPersonnes()
                && (d.annonceId() == null || d.annonceId().equals(r.annonceId()));
        return identique ? Mono.just(r) : Mono.error(new BusinessRuleException(
                "Cette clé d'idempotence a déjà servi pour une autre demande : utilisez une nouvelle clé."));
    }

    /** Contrôles puis insertion ; s'exécute dans la transaction ouverte par IdempotencyService. */
    private Mono<Reservation> creer(DemandeReservation demande, Acteur acteur) {
        Periode periode = new Periode(demande.dateArrivee(), demande.dateDepart());
        if (!periode.arrivee().isAfter(regles.aujourdhui())) {
            return Mono.error(new BusinessRuleException("L'arrivée doit être au plus tôt demain."));
        }
        return regles.maxNuits().flatMap(max -> periode.nbNuits() > max
                        ? Mono.<Hebergement>error(new BusinessRuleException(
                                "Un séjour dure au plus " + max + " nuits (RG-05)."))
                        : hebergements.findById(demande.hebergementId())
                                .switchIfEmpty(Mono.error(new NotFoundException("Hebergement introuvable"))))
                .flatMap(heb -> {
                    if (!heb.estActif()) {
                        return Mono.error(new ForbiddenException("Hebergement non actif"));
                    }
                    if (!heb.peutAccueillir(demande.nbPersonnes())) {
                        return Mono.error(new BusinessRuleException(
                                "Le nombre de personnes dépasse la capacité (" + heb.capaciteMax() + ") (RG-04)."));
                    }
                    return verifierPasProprietaire(heb, acteur)
                            .then(annoncePubliee(heb, demande.annonceId()))
                            .flatMap(annonce -> Mono.zip(
                                    contributions.findByAnnonceId(annonce.id()).collectList(),
                                    references.generer("RES"),
                                    dateLimite(periode))
                                    .flatMap(t -> reservations.save(Reservation.demande(heb.id(), annonce.id(),
                                            acteur.actorId(), t.getT2(), periode, demande.nbPersonnes(), t.getT3(),
                                            strategy.calculerParticipation(heb, periode, t.getT1()),
                                            demande.idempotencyKey()))));
                });
    }

    /** RG-09 : on ne réserve pas sa propre annonce. */
    private Mono<Void> verifierPasProprietaire(Hebergement heb, Acteur acteur) {
        return businessActors.monBusinessActor(acteur)
                .map(BusinessActorInfo::id)
                .onErrorResume(e -> Mono.empty())   // invité sans profil hôte, ou Kernel muet : rien à comparer
                .filter(heb::appartientA)
                .flatMap(x -> Mono.<Void>error(new ForbiddenException("On ne réserve pas sa propre annonce (RG-09).")))
                .then();
    }

    /** RG-15 : seule une annonce PUBLIEE liée à l'hébergement accepte de nouvelles demandes. */
    private Mono<Annonce> annoncePubliee(Hebergement heb, UUID annonceId) {
        Flux<UUID> candidates = annonceId != null ? Flux.just(annonceId) : liaisons.findAnnonceIdsByHebergementId(heb.id());
        return candidates
                .concatMap(annonces::findById)
                .filter(a -> a.statut() == StatutAnnonce.PUBLIEE)
                .filterWhen(a -> liaisons.findHebergementIdsByAnnonceId(a.id()).any(heb.id()::equals))
                .next()
                .switchIfEmpty(Mono.error(new BusinessRuleException(
                        "Cet hébergement n'a pas d'annonce publiée : il n'accepte pas de demande (RG-15).")));
    }

    /** RG-06 : réponse sous le délai réglé, et au plus tard au début du jour d'arrivée. */
    private Mono<Instant> dateLimite(Periode periode) {
        return regles.delaiReponse().map(delai -> {
            Instant auPlusTard = Instant.now().plus(delai);
            Instant debutSejour = periode.arrivee().atStartOfDay(regles.zone()).toInstant();
            return auPlusTard.isBefore(debutSejour) ? auPlusTard : debutSejour;
        });
    }

    // ------------------------------------------------------------------ UC8

    @Override
    public Mono<Reservation> accepter(UUID reservationId, Acteur acteur) {
        return reservationDuProprietaire(reservationId, acteur)
                .flatMap(ctx -> reservations.updateStatusIfPending(reservationId, StatutReservation.CONFIRMEE)
                        .flatMap(n -> n == 1
                                ? reservations.findById(reservationId)
                                : Mono.error(new ConflictException("Expirée ou déjà traitée")))
                        .flatMap(r -> events.publish(Evenements.reservation(TypeEvenement.ReservationAccepted, r,
                                ctx.hebergement().proprietaireBaId(), null)).thenReturn(r)));
    }

    @Override
    public Mono<Reservation> refuser(UUID reservationId, String motif, Acteur acteur) {
        if (motif == null || motif.isBlank()) {
            return Mono.error(new BusinessRuleException("Le motif du refus est obligatoire."));
        }
        return reservationDuProprietaire(reservationId, acteur)
                .flatMap(ctx -> reservations.updateStatusWithMotif(reservationId,
                                Set.of(StatutReservation.EN_ATTENTE), StatutReservation.REFUSEE, motif.trim())
                        .flatMap(n -> n == 1
                                ? reservations.findById(reservationId)
                                : Mono.error(new ConflictException("Expirée ou déjà traitée")))
                        .flatMap(r -> events.publish(Evenements.reservation(TypeEvenement.ReservationRefused, r,
                                ctx.hebergement().proprietaireBaId(), motif.trim())).thenReturn(r)));
    }

    private record Contexte(Reservation reservation, Hebergement hebergement) {
    }

    /** BusinessActor validé (actor-core) + propriétaire de l'hébergement visé (RG-08). */
    private Mono<Contexte> reservationDuProprietaire(UUID reservationId, Acteur acteur) {
        return businessActors.hebergeurValide(acteur)
                .flatMap(baId -> reservations.findById(reservationId)
                        .switchIfEmpty(Mono.error(new NotFoundException("Réservation introuvable")))
                        .flatMap(r -> hebergements.findById(r.hebergementId())
                                .switchIfEmpty(Mono.error(new NotFoundException("Hebergement introuvable")))
                                .flatMap(h -> h.appartientA(baId)
                                        ? Mono.just(new Contexte(r, h))
                                        : Mono.error(new ForbiddenException(
                                                "Cette réservation ne concerne pas vos hébergements.")))));
    }

    // ------------------------------------------------------------------ UC5

    @Override
    public Mono<Reservation> annuler(UUID reservationId, Acteur acteur) {
        return reservations.findById(reservationId)
                .switchIfEmpty(Mono.error(new NotFoundException("Réservation introuvable")))
                .flatMap(r -> {
                    if (!r.appartientA(acteur.actorId())) {
                        return Mono.error(new ForbiddenException("Cette réservation n'est pas la vôtre."));
                    }
                    if (r.statut() != StatutReservation.EN_ATTENTE && r.statut() != StatutReservation.CONFIRMEE) {
                        return Mono.error(new ConflictException("Cette réservation ne peut plus être annulée."));
                    }
                    if (!r.periode().arrivee().isAfter(regles.aujourdhui())) {
                        return Mono.error(new ConflictException("Trop tard : le séjour a commencé."));
                    }
                    return reservations.updateStatusToCancelled(reservationId, acteur.actorId(), regles.aujourdhui())
                            .flatMap(n -> n == 1
                                    ? reservations.findById(reservationId)
                                    : Mono.error(new ConflictException("Cette réservation vient de changer d'état.")))
                            .flatMap(annulee -> hebergements.findById(annulee.hebergementId())
                                    .flatMap(h -> events.publish(Evenements.reservation(
                                            TypeEvenement.ReservationCancelledByInvite, annulee,
                                            h.proprietaireBaId(), null)))
                                    .thenReturn(annulee));
                });
    }

    // ------------------------------------------------------------------ UC6

    @Override
    public Flux<Reservation> mes(Acteur acteur, StatutReservation filtre) {
        return reservations.findByInviteId(acteur.actorId())
                .filter(r -> filtre == null || r.statut() == filtre);
    }
}
