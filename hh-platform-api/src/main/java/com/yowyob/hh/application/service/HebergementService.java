package com.yowyob.hh.application.service;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.in.Acteur;
import com.yowyob.hh.application.port.in.ConfigurerChargesUseCase;
import com.yowyob.hh.application.port.in.ConsulterHebergementUseCase;
import com.yowyob.hh.application.port.in.CreationAnnonce;
import com.yowyob.hh.application.port.in.ModifierHebergementUseCase;
import com.yowyob.hh.application.port.in.RetirerHebergementUseCase;
import com.yowyob.hh.application.port.out.AnnonceHebergementRepositoryPort;
import com.yowyob.hh.application.port.out.AnnonceRepositoryPort;
import com.yowyob.hh.application.port.out.Cache;
import com.yowyob.hh.application.port.out.EventPublisher;
import com.yowyob.hh.application.port.out.HebergementRepositoryPort;
import com.yowyob.hh.application.port.out.ReservationRepositoryPort;
import com.yowyob.hh.application.port.out.TransactionOperator;
import com.yowyob.hh.domain.enums.StatutAnnonce;
import com.yowyob.hh.domain.enums.StatutHebergement;
import com.yowyob.hh.domain.event.TypeEvenement;
import com.yowyob.hh.domain.exception.ConflictException;
import com.yowyob.hh.domain.exception.ForbiddenException;
import com.yowyob.hh.domain.exception.NotFoundException;
import com.yowyob.hh.domain.model.Charges;
import com.yowyob.hh.domain.model.Hebergement;
import com.yowyob.hh.domain.model.HebergementDonnees;
import com.yowyob.hh.domain.model.Localisation;

/** Hébergements : création (via UC10), charges (UC13), consultation, modification (UC23), retrait (UC24). */
@Service
public class HebergementService implements ConfigurerChargesUseCase, ConsulterHebergementUseCase,
        ModifierHebergementUseCase, RetirerHebergementUseCase {

    private static final EnumSet<StatutAnnonce> NON_ARCHIVEES = EnumSet.complementOf(
            EnumSet.of(StatutAnnonce.ARCHIVEE));

    private final HebergementRepositoryPort hebergements;
    private final ReservationRepositoryPort reservations;
    private final AnnonceRepositoryPort annonces;
    private final AnnonceHebergementRepositoryPort liaisons;
    private final BusinessActorResolver businessActors;
    private final TransactionOperator tx;
    private final EventPublisher events;
    private final ReglesPlateforme regles;
    private final Cache cache;

    public HebergementService(HebergementRepositoryPort hebergements, ReservationRepositoryPort reservations,
            AnnonceRepositoryPort annonces, AnnonceHebergementRepositoryPort liaisons,
            BusinessActorResolver businessActors, TransactionOperator tx, EventPublisher events,
            ReglesPlateforme regles, Cache cache) {
        this.hebergements = hebergements;
        this.reservations = reservations;
        this.annonces = annonces;
        this.liaisons = liaisons;
        this.businessActors = businessActors;
        this.tx = tx;
        this.events = events;
        this.regles = regles;
        this.cache = cache;
    }

    /**
     * Partie « hébergement » de l'assistant UC10 : la contribution de base est dérivée des charges,
     * (eau + électricité + internet + ménage) / nuits ouvrables. Appelé dans la transaction de UC10.
     */
    Mono<Hebergement> creer(CreationAnnonce.HebergementPart part, UUID businessActorId, String reference) {
        return Mono.fromCallable(() -> Hebergement.nouveau(part.type(), businessActorId, reference,
                        part.capaciteMax(), part.adresseId(),
                        new Localisation(part.ville(), part.quartier(), part.pointRepere(), part.latitude(),
                                part.longitude()),
                        part.equipements(),
                        new Charges(part.chargesEau(), part.chargesElectricite(), part.chargesInternet(),
                                part.chargesMenage(), part.nuitsOuvrables() == null ? 30 : part.nuitsOuvrables())))
                .flatMap(hebergements::save);
    }

    @Override
    public Mono<Hebergement> getHebergement(UUID hebergementId, Acteur acteur) {
        return duProprietaire(hebergementId, acteur);
    }

    @Override
    public Mono<Hebergement> configurerCharges(UUID hebergementId, Charges charges, Acteur acteur) {
        return duProprietaire(hebergementId, acteur)
                .flatMap(h -> tx.transactional(
                                hebergements.updateCharges(h.id(), charges, charges.contributionBase())
                                        .then(hebergements.findById(h.id())))
                        .flatMap(maj -> events.publish(Evenements.hebergement(
                                        TypeEvenement.HebergementChargesModifiees, maj,
                                        Map.of("contributionBase", maj.contributionBase().toPlainString())))
                                .then(HebergementDashboardService.invalider(cache, maj.proprietaireBaId()))
                                .thenReturn(maj)));
    }

    @Override
    public Mono<Hebergement> modifier(UUID hebergementId, MiseAJourHebergement m, Acteur acteur) {
        return duProprietaire(hebergementId, acteur)
                .flatMap(h -> {
                    if (h.statut() != StatutHebergement.ACTIF) {
                        return Mono.error(new ConflictException("Un hébergement retiré ne se modifie plus."));
                    }
                    Hebergement modifie = appliquer(h, m);
                    Mono<Void> controle = m.capaciteMax() != null && m.capaciteMax() < h.capaciteMax()
                            ? verifierCapacite(h.id(), m.capaciteMax())
                            : Mono.empty();
                    return controle
                            .then(tx.transactional(hebergements.update(modifie).then(hebergements.findById(h.id()))))
                            .flatMap(maj -> events.publish(Evenements.hebergement(TypeEvenement.HebergementModifie,
                                            maj, null))
                                    .then(HebergementDashboardService.invalider(cache, maj.proprietaireBaId()))
                                    .thenReturn(maj));
                });
    }

    /** UC23 : une baisse de capacité ne doit pas rendre invalide une réservation à venir (RG-04). */
    private Mono<Void> verifierCapacite(UUID hebergementId, int nouvelleCapacite) {
        return reservations.findActiveByHebergement(hebergementId, regles.aujourdhui())
                .filter(r -> r.nbPersonnes() > nouvelleCapacite)
                .hasElements()
                .flatMap(conflit -> conflit
                        ? Mono.error(new ConflictException(
                                "Des réservations à venir dépassent cette capacité : réduisez-la après leur séjour."))
                        : Mono.empty());
    }

    private static Hebergement appliquer(Hebergement h, MiseAJourHebergement m) {
        HebergementDonnees d = h.donnees();
        if (m.capaciteMax() != null) {
            d = d.avecCapacite(m.capaciteMax());
        }
        if (m.equipements() != null) {
            d = d.avecEquipements(m.equipements());
        }
        Localisation l = d.localisation();
        if (m.ville() != null || m.quartier() != null || m.pointRepere() != null || m.latitude() != null
                || m.adresseId() != null) {
            d = d.avecLocalisation(new Localisation(
                    m.ville() != null ? m.ville() : l.ville(),
                    m.quartier() != null ? m.quartier() : l.quartier(),
                    m.pointRepere() != null ? m.pointRepere() : l.pointRepere(),
                    m.latitude() != null ? m.latitude() : l.latitude(),
                    m.longitude() != null ? m.longitude() : l.longitude()),
                    m.adresseId() != null ? m.adresseId() : d.adresseId());
        }
        if (m.chargesEau() != null || m.chargesElectricite() != null || m.chargesInternet() != null
                || m.chargesMenage() != null || m.nuitsOuvrables() != null) {
            Charges c = d.charges();
            d = d.avecCharges(new Charges(
                    valeur(m.chargesEau(), c.eau()), valeur(m.chargesElectricite(), c.electricite()),
                    valeur(m.chargesInternet(), c.internet()), valeur(m.chargesMenage(), c.menage()),
                    m.nuitsOuvrables() != null ? m.nuitsOuvrables() : c.nuitsOuvrables()));
        }
        return h.avec(d);
    }

    private static BigDecimal valeur(BigDecimal nouvelle, BigDecimal actuelle) {
        return nouvelle != null ? nouvelle : actuelle;
    }

    /**
     * UC24 : suppression logique. Refusée s'il reste des réservations à venir ; sinon l'hébergement
     * passe RETIRE, ses liaisons sont supprimées et ses annonces archivées, en une transaction.
     */
    @Override
    public Mono<Hebergement> retirer(UUID hebergementId, Acteur acteur) {
        return duProprietaire(hebergementId, acteur)
                .flatMap(h -> {
                    if (h.statut() != StatutHebergement.ACTIF) {
                        return Mono.error(new ConflictException("Cet hébergement est déjà retiré."));
                    }
                    return reservations.findActiveByHebergement(h.id(), regles.aujourdhui()).hasElements()
                            .flatMap(actives -> actives
                                    ? Mono.error(new ConflictException(
                                            "Des réservations à venir existent : impossible de retirer l'hébergement."))
                                    : liaisons.findAnnonceIdsByHebergementId(h.id()).collectList())
                            .flatMap(annonceIds -> tx.transactional(
                                    hebergements.updateStatut(h.id(), StatutHebergement.ACTIF, StatutHebergement.RETIRE)
                                            .flatMap(n -> n == 1 ? Mono.just(n) : Mono.error(new ConflictException(
                                                    "Cet hébergement vient de changer d'état.")))
                                            .then(liaisons.deleteByHebergementId(h.id()))
                                            .thenMany(Flux.fromIterable(annonceIds).concatMap(id ->
                                                    annonces.updateStatut(id, NON_ARCHIVEES, StatutAnnonce.ARCHIVEE)))
                                            .then(hebergements.findById(h.id())))
                                    .flatMap(retire -> events.publish(Evenements.hebergement(
                                                    TypeEvenement.HebergementRetire, retire,
                                                    Map.of("annoncesArchivees", annonceIds.toString())))
                                            .then(HebergementDashboardService.invalider(cache,
                                                    retire.proprietaireBaId()))
                                            .thenReturn(retire)));
                });
    }

    Mono<Hebergement> duProprietaire(UUID hebergementId, Acteur acteur) {
        return businessActors.hebergeur(acteur)
                .flatMap(ba -> hebergements.findById(hebergementId)
                        .switchIfEmpty(Mono.error(new NotFoundException("Hebergement introuvable")))
                        .flatMap(h -> h.appartientA(ba)
                                ? Mono.just(h)
                                : Mono.error(new ForbiddenException("Cet hébergement n'est pas le vôtre."))));
    }
}
