package com.yowyob.hh.application.service;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.in.Acteur;
import com.yowyob.hh.application.port.in.TrancherLitigeUseCase;
import com.yowyob.hh.application.port.out.EventPublisher;
import com.yowyob.hh.application.port.out.HebergementRepositoryPort;
import com.yowyob.hh.application.port.out.NotificationRepositoryPort;
import com.yowyob.hh.application.port.out.ReservationRepositoryPort;
import com.yowyob.hh.application.port.out.TransactionOperator;
import com.yowyob.hh.domain.enums.StatutReservation;
import com.yowyob.hh.domain.event.EvenementDomaine;
import com.yowyob.hh.domain.event.TypeEvenement;
import com.yowyob.hh.domain.exception.BusinessRuleException;
import com.yowyob.hh.domain.exception.ConflictException;
import com.yowyob.hh.domain.exception.NotFoundException;
import com.yowyob.hh.domain.model.Notification;
import com.yowyob.hh.domain.model.Reservation;

/**
 * UC16 — L'administrateur tranche un litige en annulant une réservation confirmée (ANNULEE_HOTE).
 * Annulation et notifications des deux parties forment une seule transaction ACID ; l'événement est
 * publié après validation. Les notifications portent l'identifiant de l'événement : le consommateur
 * Kafka ne les dupliquera pas.
 */
@Service
public class LitigeService implements TrancherLitigeUseCase {

    private final ReservationRepositoryPort reservations;
    private final HebergementRepositoryPort hebergements;
    private final NotificationRepositoryPort notifications;
    private final TransactionOperator tx;
    private final EventPublisher events;

    public LitigeService(ReservationRepositoryPort reservations, HebergementRepositoryPort hebergements,
            NotificationRepositoryPort notifications, TransactionOperator tx, EventPublisher events) {
        this.reservations = reservations;
        this.hebergements = hebergements;
        this.notifications = notifications;
        this.tx = tx;
        this.events = events;
    }

    @Override
    public Mono<Reservation> trancher(UUID reservationId, String motif, Acteur admin) {
        if (motif == null || motif.isBlank()) {
            return Mono.error(new BusinessRuleException("La décision doit être motivée."));
        }
        String m = motif.trim();
        return reservations.findById(reservationId)
                .switchIfEmpty(Mono.error(new NotFoundException("Réservation introuvable")))
                .flatMap(r -> hebergements.findById(r.hebergementId()).flatMap(h -> {
                    EvenementDomaine evenement = Evenements.reservation(TypeEvenement.ReservationCancelledByAdmin, r,
                            h.proprietaireBaId(), m);
                    String texte = "Litige tranché : la réservation " + libelle(r) + " est annulée. Motif : " + m;
                    return tx.transactional(reservations.updateStatusWithMotif(reservationId,
                                    List.of(StatutReservation.CONFIRMEE), StatutReservation.ANNULEE_HOTE, m)
                                    .flatMap(n -> n == 1
                                            ? notifications.save(Notification.nouvelle(r.inviteActorId(), texte,
                                                            evenement.eventId()))
                                                    .then(notifications.save(Notification.nouvelle(
                                                            h.proprietaireBaId(), texte, evenement.eventId())))
                                                    .then(reservations.findById(reservationId))
                                            : Mono.error(new ConflictException(
                                                    "Seule une réservation confirmée peut être annulée par décision."))))
                            .flatMap(annulee -> events.publish(evenement).thenReturn(annulee));
                }));
    }

    private static String libelle(Reservation r) {
        return r.reference() != null ? r.reference() : r.id().toString();
    }
}
