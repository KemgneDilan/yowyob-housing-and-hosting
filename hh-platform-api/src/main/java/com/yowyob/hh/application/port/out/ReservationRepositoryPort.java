package com.yowyob.hh.application.port.out;

import java.time.LocalDate;
import java.util.Collection;
import java.util.UUID;
import com.yowyob.hh.domain.enums.StatutReservation;
import com.yowyob.hh.domain.model.Periode;
import com.yowyob.hh.domain.model.Reservation;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ReservationRepositoryPort {
    /** Insertion ; la contrainte EXCLUDE ou un trigger lève une erreur 23P01 en cas de chevauchement. */
    Mono<Reservation> save(Reservation reservation);

    Mono<Reservation> findById(UUID id);

    Mono<Reservation> findByIdempotencyKey(UUID inviteActorId, String idempotencyKey);

    /** UC8 : EN_ATTENTE → statut, seulement si la demande n'a pas expiré (date_limite > maintenant). */
    Mono<Integer> updateStatusIfPending(UUID id, StatutReservation statut);

    /** Transition conditionnelle avec motif (refus, litige). */
    Mono<Integer> updateStatusWithMotif(UUID id, Collection<StatutReservation> attendus, StatutReservation statut,
            String motif);

    /** UC5 : annulation par l'invité, seulement avant l'arrivée et depuis EN_ATTENTE ou CONFIRMEE. */
    Mono<Integer> updateStatusToCancelled(UUID id, UUID inviteActorId, LocalDate aujourdhui);

    /** UC17 : passe en EXPIREE un lot de demandes échues (FOR UPDATE SKIP LOCKED) et le renvoie. */
    Flux<ReservationEchue> expireBatch(int limit);

    /** UC18 : passe en TERMINEE un lot de séjours confirmés dont le départ est atteint. */
    Flux<ReservationEchue> completeBatch(int limit, LocalDate aujourdhui);

    Mono<Boolean> existsActiveReservation(UUID hebergementId, Periode periode);

    Flux<Reservation> findByInviteId(UUID inviteActorId);

    /** Réservations EN_ATTENTE ou CONFIRMEE dont le départ est après {@code aujourdhui}. */
    Flux<Reservation> findActiveByHebergement(UUID hebergementId, LocalDate aujourdhui);

    Flux<Reservation> findActiveByHebergementIds(Collection<UUID> hebergementIds, LocalDate aujourdhui);

    /** Réservations occupant le calendrier sur la période (EN_ATTENTE, CONFIRMEE, TERMINEE). */
    Flux<Reservation> findOccupantes(UUID hebergementId, Periode periode);

    /** Réservation traitée par un lot, avec le propriétaire de l'hébergement (destinataire des événements). */
    record ReservationEchue(Reservation reservation, UUID proprietaireBaId) {
    }
}
