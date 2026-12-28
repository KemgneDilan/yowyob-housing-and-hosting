package com.yowyob.hh.application.service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.in.Acteur;
import com.yowyob.hh.application.port.in.BloquerDatesUseCase;
import com.yowyob.hh.application.port.in.Calendrier;
import com.yowyob.hh.application.port.in.ConsulterCalendrierUseCase;
import com.yowyob.hh.application.port.in.MaintenanceAutoUseCase;
import com.yowyob.hh.application.port.out.BlocageRepositoryPort;
import com.yowyob.hh.application.port.out.Cache;
import com.yowyob.hh.application.port.out.EventPublisher;
import com.yowyob.hh.application.port.out.HebergementRepositoryPort;
import com.yowyob.hh.application.port.out.ReservationRepositoryPort;
import com.yowyob.hh.domain.enums.TypeBlocage;
import com.yowyob.hh.domain.event.TypeEvenement;
import com.yowyob.hh.domain.exception.ConflictException;
import com.yowyob.hh.domain.exception.ForbiddenException;
import com.yowyob.hh.domain.exception.NotFoundException;
import com.yowyob.hh.domain.model.Blocage;
import com.yowyob.hh.domain.model.Hebergement;
import com.yowyob.hh.domain.model.Periode;
import com.yowyob.hh.domain.model.Reservation;

/** UC3 (calendrier), UC14a (blocages manuels), UC14b (maintenance automatique après séjour). */
@Service
public class CalendrierService implements ConsulterCalendrierUseCase, BloquerDatesUseCase, MaintenanceAutoUseCase {

    private static final Logger LOGGER = LoggerFactory.getLogger(CalendrierService.class);

    private final HebergementRepositoryPort hebergements;
    private final ReservationRepositoryPort reservations;
    private final BlocageRepositoryPort blocages;
    private final BusinessActorResolver businessActors;
    private final ReferenceService references;
    private final EventPublisher events;
    private final ReglesPlateforme regles;
    private final Cache cache;

    public CalendrierService(HebergementRepositoryPort hebergements, ReservationRepositoryPort reservations,
            BlocageRepositoryPort blocages, BusinessActorResolver businessActors, ReferenceService references,
            EventPublisher events, ReglesPlateforme regles, Cache cache) {
        this.hebergements = hebergements;
        this.reservations = reservations;
        this.blocages = blocages;
        this.businessActors = businessActors;
        this.references = references;
        this.events = events;
        this.regles = regles;
        this.cache = cache;
    }

    @Override
    public Mono<Calendrier> getCalendrier(UUID hebergementId, YearMonth mois) {
        YearMonth m = mois == null ? YearMonth.from(regles.aujourdhui()) : mois;
        Periode periode = new Periode(m.atDay(1), m.plusMonths(1).atDay(1));
        return hebergements.findById(hebergementId)
                .switchIfEmpty(Mono.error(new NotFoundException("Hebergement introuvable")))
                // Réservations et blocages sont lus en parallèle.
                .flatMap(h -> Mono.zip(
                        reservations.findOccupantes(hebergementId, periode).collectList(),
                        blocages.findActifsByHebergement(hebergementId, periode).collectList()))
                .map(t -> new Calendrier(hebergementId, m, fusionner(periode, t.getT1(), t.getT2())));
    }

    /** Jour par jour : un blocage l'emporte (il dit pourquoi), puis une réservation, sinon libre. */
    private static List<Calendrier.JourDispo> fusionner(Periode mois, List<Reservation> res, List<Blocage> blocs) {
        List<Calendrier.JourDispo> jours = new ArrayList<>();
        for (LocalDate d = mois.arrivee(); d.isBefore(mois.depart()); d = d.plusDays(1)) {
            LocalDate jour = d;
            Calendrier.EtatJour etat = blocs.stream().filter(b -> b.periode().contient(jour)).findFirst()
                    .map(b -> b.type() == TypeBlocage.MAINTENANCE
                            ? Calendrier.EtatJour.MAINTENANCE : Calendrier.EtatJour.USAGE_PERSONNEL)
                    .orElseGet(() -> res.stream().anyMatch(r -> r.periode().contient(jour))
                            ? Calendrier.EtatJour.RESERVE : Calendrier.EtatJour.LIBRE);
            jours.add(new Calendrier.JourDispo(jour, etat));
        }
        return jours;
    }

    @Override
    public Mono<Blocage> bloquerDates(UUID hebergementId, Periode periode, TypeBlocage type, Acteur acteur) {
        return hebergementDuProprietaire(hebergementId, acteur)
                .flatMap(h -> references.generer("BLQ")
                        .flatMap(ref -> blocages.save(Blocage.nouveau(h.id(), ref, periode,
                                type == null ? TypeBlocage.MAINTENANCE : type)))
                        .flatMap(b -> publier(TypeEvenement.BlocageCree, h, b).then(invaliderTableau(h))
                                .thenReturn(b)));
    }

    @Override
    public Mono<Blocage> terminerBlocage(UUID blocageId, Acteur acteur) {
        return blocages.findById(blocageId)
                .switchIfEmpty(Mono.error(new NotFoundException("Blocage introuvable")))
                .flatMap(b -> hebergementDuProprietaire(b.hebergementId(), acteur)
                        .flatMap(h -> blocages.terminer(blocageId)
                                .flatMap(n -> n == 1
                                        ? blocages.findById(blocageId)
                                        : Mono.error(new ConflictException("Ce blocage est déjà terminé.")))
                                .flatMap(fini -> publier(TypeEvenement.BlocageTermine, h, fini).thenReturn(fini))));
    }

    /**
     * UC14b : une nuit de maintenance à partir du jour de départ. Idempotent (un événement relu ne
     * crée pas un second blocage) et sans échec si l'invité suivant arrive le jour même : la
     * maintenance n'est alors pas posée (le calendrier a priorité sur l'entretien automatique).
     */
    @Override
    public Mono<Blocage> creerBlocageAuto(UUID hebergementId, LocalDate jourDepart) {
        Periode nuit = new Periode(jourDepart, jourDepart.plusDays(1));
        return blocages.findActifByHebergementAndType(hebergementId, TypeBlocage.MAINTENANCE)
                .filter(b -> b.periode().chevauche(nuit))
                .next()
                .switchIfEmpty(Mono.defer(() -> hebergements.findById(hebergementId)
                        .flatMap(h -> references.generer("BLQ")
                                .flatMap(ref -> blocages.save(Blocage.nouveau(hebergementId, ref, nuit,
                                        TypeBlocage.MAINTENANCE)))
                                .flatMap(b -> publier(TypeEvenement.BlocageCree, h, b).thenReturn(b)))
                        .onErrorResume(ConflictException.class, e -> {
                            LOGGER.info("Maintenance auto non posée sur {} le {} : nuit déjà réservée",
                                    hebergementId, jourDepart);
                            return Mono.empty();
                        })));
    }

    private Mono<Hebergement> hebergementDuProprietaire(UUID hebergementId, Acteur acteur) {
        return businessActors.hebergeur(acteur)
                .flatMap(ba -> hebergements.findById(hebergementId)
                        .switchIfEmpty(Mono.error(new NotFoundException("Hebergement introuvable")))
                        .flatMap(h -> h.appartientA(ba)
                                ? Mono.just(h)
                                : Mono.error(new ForbiddenException("Cet hébergement n'est pas le vôtre."))));
    }

    private Mono<Void> publier(TypeEvenement type, Hebergement h, Blocage b) {
        return events.publish(Evenements.hebergement(type, h, Map.of(
                "blocageId", b.id().toString(), "typeBlocage", b.type().name(),
                "debut", b.periode().arrivee().toString(), "fin", b.periode().depart().toString())));
    }

    private Mono<Void> invaliderTableau(Hebergement h) {
        return HebergementDashboardService.invalider(cache, h.proprietaireBaId());
    }
}
