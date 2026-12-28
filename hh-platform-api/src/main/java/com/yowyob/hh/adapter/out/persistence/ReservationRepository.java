package com.yowyob.hh.adapter.out.persistence;

import java.time.LocalDate;
import java.util.Collection;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Requêtes réactives sur reservation. Les lots (expiration, complétion) sont dans l'adaptateur. */
public interface ReservationRepository extends ReactiveCrudRepository<ReservationEntity, UUID> {

    /** Verrou optimiste : n'aboutit que si la demande est toujours en attente ET non échue. */
    @Modifying
    @Query("UPDATE reservation SET statut = :statut, updated_at = NOW() "
            + "WHERE id = :id AND statut = 'EN_ATTENTE' AND date_limite > NOW()")
    Mono<Integer> updateStatusIfPending(UUID id, String statut);

    @Modifying
    @Query("UPDATE reservation SET statut = :statut, motif_annulation = :motif, updated_at = NOW() "
            + "WHERE id = :id AND statut IN (:attendus)")
    Mono<Integer> updateStatusWithMotif(UUID id, Collection<String> attendus, String statut, String motif);

    @Modifying
    @Query("UPDATE reservation SET statut = 'ANNULEE_INVITE', updated_at = NOW() "
            + "WHERE id = :id AND invite_actor_id = :inviteActorId "
            + "AND statut IN ('EN_ATTENTE','CONFIRMEE') AND date_arrivee > :aujourdhui")
    Mono<Integer> updateStatusToCancelled(UUID id, UUID inviteActorId, LocalDate aujourdhui);

    @Query("SELECT EXISTS (SELECT 1 FROM reservation WHERE hebergement_id = :hebergementId "
            + "AND statut IN ('EN_ATTENTE','CONFIRMEE','TERMINEE') "
            + "AND sejour && daterange(:arrivee, :depart, '[)'))")
    Mono<Boolean> existsActiveReservation(UUID hebergementId, LocalDate arrivee, LocalDate depart);

    Flux<ReservationEntity> findByInviteActorIdOrderByCreatedAtDesc(UUID inviteActorId);

    Mono<ReservationEntity> findByInviteActorIdAndIdempotencyKey(UUID inviteActorId, String idempotencyKey);

    @Query("SELECT * FROM reservation WHERE hebergement_id = :hebergementId "
            + "AND statut IN ('EN_ATTENTE','CONFIRMEE') AND date_depart > :aujourdhui ORDER BY date_arrivee")
    Flux<ReservationEntity> findActiveByHebergement(UUID hebergementId, LocalDate aujourdhui);

    @Query("SELECT * FROM reservation WHERE hebergement_id IN (:ids) "
            + "AND statut IN ('EN_ATTENTE','CONFIRMEE') AND date_depart > :aujourdhui ORDER BY date_arrivee")
    Flux<ReservationEntity> findActiveByHebergementIds(Collection<UUID> ids, LocalDate aujourdhui);

    @Query("SELECT * FROM reservation WHERE hebergement_id = :hebergementId "
            + "AND statut IN ('EN_ATTENTE','CONFIRMEE','TERMINEE') "
            + "AND sejour && daterange(:debut, :fin, '[)') ORDER BY date_arrivee")
    Flux<ReservationEntity> findOccupantes(UUID hebergementId, LocalDate debut, LocalDate fin);
}
