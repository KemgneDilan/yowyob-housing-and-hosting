package com.yowyob.hh.adapter.out.persistence;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import io.r2dbc.spi.Row;
import io.r2dbc.spi.RowMetadata;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.out.ReservationRepositoryPort;
import com.yowyob.hh.domain.enums.StatutReservation;
import com.yowyob.hh.domain.exception.ConflictException;
import com.yowyob.hh.domain.exception.IdempotencyKeyReusedException;
import com.yowyob.hh.domain.model.Periode;
import com.yowyob.hh.domain.model.Reservation;

@Repository
public class ReservationRepositoryAdapter implements ReservationRepositoryPort {

    /**
     * Lots des tâches planifiées. Une seule instruction : sélection verrouillée (SKIP LOCKED, donc sûre
     * avec plusieurs répliques), mise à jour, puis jointure pour connaître le propriétaire.
     */
    private static final String LOT = """
            WITH lot AS (
                SELECT id FROM reservation WHERE %s ORDER BY %s LIMIT :limit FOR UPDATE SKIP LOCKED
            ), maj AS (
                UPDATE reservation r SET statut = '%s', updated_at = NOW() FROM lot WHERE r.id = lot.id RETURNING r.*
            )
            SELECT maj.*, h.proprietaire_ba_id AS proprietaire_ba_id
            FROM maj JOIN hebergement h ON h.id = maj.hebergement_id""";

    private final ReservationRepository repository;
    private final R2dbcEntityTemplate template;
    private final DatabaseClient db;

    public ReservationRepositoryAdapter(ReservationRepository repository, R2dbcEntityTemplate template,
            DatabaseClient db) {
        this.repository = repository;
        this.template = template;
        this.db = db;
    }

    @Override
    public Mono<Reservation> save(Reservation reservation) {
        return template.insert(toEntity(reservation)).map(ReservationRepositoryAdapter::toDomain)
                .onErrorMap(PersistenceErrors::estChevauchement,
                        e -> new ConflictException("Ces dates sont déjà prises pour cet hébergement.", e))
                .onErrorMap(e -> PersistenceErrors.estDoublon(e, "uq_reservation_idempotency"),
                        e -> new IdempotencyKeyReusedException("Cette demande a déjà été enregistrée.", e));
    }

    @Override
    public Mono<Reservation> findById(UUID id) {
        return repository.findById(id).map(ReservationRepositoryAdapter::toDomain);
    }

    @Override
    public Mono<Reservation> findByIdempotencyKey(UUID inviteActorId, String idempotencyKey) {
        return repository.findByInviteActorIdAndIdempotencyKey(inviteActorId, idempotencyKey)
                .map(ReservationRepositoryAdapter::toDomain);
    }

    @Override
    public Mono<Integer> updateStatusIfPending(UUID id, StatutReservation statut) {
        return repository.updateStatusIfPending(id, statut.name())
                .onErrorMap(PersistenceErrors::estChevauchement,
                        e -> new ConflictException("Ces dates ne sont plus disponibles.", e));
    }

    @Override
    public Mono<Integer> updateStatusWithMotif(UUID id, Collection<StatutReservation> attendus,
            StatutReservation statut, String motif) {
        return repository.updateStatusWithMotif(id, attendus.stream().map(Enum::name).toList(), statut.name(), motif);
    }

    @Override
    public Mono<Integer> updateStatusToCancelled(UUID id, UUID inviteActorId, LocalDate aujourdhui) {
        return repository.updateStatusToCancelled(id, inviteActorId, aujourdhui);
    }

    @Override
    public Flux<ReservationEchue> expireBatch(int limit) {
        return lot(LOT.formatted("statut = 'EN_ATTENTE' AND date_limite <= NOW()", "date_limite", "EXPIREE"), limit,
                null);
    }

    @Override
    public Flux<ReservationEchue> completeBatch(int limit, LocalDate aujourdhui) {
        return lot(LOT.formatted("statut = 'CONFIRMEE' AND date_depart <= :aujourdhui", "date_depart", "TERMINEE"),
                limit, aujourdhui);
    }

    private Flux<ReservationEchue> lot(String sql, int limit, LocalDate aujourdhui) {
        DatabaseClient.GenericExecuteSpec spec = db.sql(sql).bind("limit", limit);
        if (aujourdhui != null) {
            spec = spec.bind("aujourdhui", aujourdhui);
        }
        return spec.map(this::echue).all();
    }

    private ReservationEchue echue(Row row, RowMetadata metadata) {
        ReservationEntity entity = template.getConverter().read(ReservationEntity.class, row, metadata);
        return new ReservationEchue(toDomain(entity), row.get("proprietaire_ba_id", UUID.class));
    }

    @Override
    public Mono<Boolean> existsActiveReservation(UUID hebergementId, Periode periode) {
        return repository.existsActiveReservation(hebergementId, periode.arrivee(), periode.depart());
    }

    @Override
    public Flux<Reservation> findByInviteId(UUID inviteActorId) {
        return repository.findByInviteActorIdOrderByCreatedAtDesc(inviteActorId)
                .map(ReservationRepositoryAdapter::toDomain);
    }

    @Override
    public Flux<Reservation> findActiveByHebergement(UUID hebergementId, LocalDate aujourdhui) {
        return repository.findActiveByHebergement(hebergementId, aujourdhui).map(ReservationRepositoryAdapter::toDomain);
    }

    @Override
    public Flux<Reservation> findActiveByHebergementIds(Collection<UUID> hebergementIds, LocalDate aujourdhui) {
        if (hebergementIds.isEmpty()) {
            return Flux.empty();
        }
        return repository.findActiveByHebergementIds(List.copyOf(hebergementIds), aujourdhui)
                .map(ReservationRepositoryAdapter::toDomain);
    }

    @Override
    public Flux<Reservation> findOccupantes(UUID hebergementId, Periode periode) {
        return repository.findOccupantes(hebergementId, periode.arrivee(), periode.depart())
                .map(ReservationRepositoryAdapter::toDomain);
    }

    private static ReservationEntity toEntity(Reservation r) {
        return new ReservationEntity(r.id(), r.reference(), r.hebergementId(), r.annonceId(), r.inviteActorId(),
                r.periode().arrivee(), r.periode().depart(), r.nbPersonnes(), r.statut().name(), r.dateLimite(),
                r.participation(), r.nature(), r.mentionLegale(), r.motifAnnulation(), r.idempotencyKey(),
                r.createdAt(), r.updatedAt());
    }

    static Reservation toDomain(ReservationEntity e) {
        return new Reservation(e.id(), e.reference(), e.hebergementId(), e.annonceId(), e.inviteActorId(),
                new Periode(e.dateArrivee(), e.dateDepart()), e.nbPersonnes(), StatutReservation.valueOf(e.statut()),
                e.dateLimite(), e.participation(), e.nature(), e.mentionLegale(), e.motifAnnulation(),
                e.idempotencyKey(), e.createdAt(), e.updatedAt());
    }
}
