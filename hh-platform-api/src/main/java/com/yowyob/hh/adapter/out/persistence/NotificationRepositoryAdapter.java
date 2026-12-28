package com.yowyob.hh.adapter.out.persistence;

import java.util.Collection;
import java.util.UUID;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.out.NotificationRepositoryPort;
import com.yowyob.hh.domain.model.Notification;

@Repository
public class NotificationRepositoryAdapter implements NotificationRepositoryPort {

    private final NotificationRepository repository;
    private final DatabaseClient db;

    public NotificationRepositoryAdapter(NotificationRepository repository, DatabaseClient db) {
        this.repository = repository;
        this.db = db;
    }

    /** ON CONFLICT DO NOTHING : un événement relu ne duplique pas la notification. */
    @Override
    public Mono<Boolean> save(Notification n) {
        DatabaseClient.GenericExecuteSpec spec = db.sql("""
                INSERT INTO notification (id, actor_id, message, lu, date_creation, event_id)
                VALUES (:id, :actor, :message, :lu, :date, :event)
                ON CONFLICT (event_id, actor_id) DO NOTHING""")
                .bind("id", n.id()).bind("actor", n.destinataireId()).bind("message", n.message())
                .bind("lu", n.lu()).bind("date", n.dateCreation());
        spec = n.eventId() == null ? spec.bindNull("event", UUID.class) : spec.bind("event", n.eventId());
        return spec.fetch().rowsUpdated().map(count -> count > 0);
    }

    @Override
    public Flux<Notification> findByDestinataires(Collection<UUID> destinataires) {
        return repository.findByActorIdInOrderByDateCreationDesc(destinataires)
                .map(e -> new Notification(e.id(), e.actorId(), e.message(), Boolean.TRUE.equals(e.lu()),
                        e.dateCreation(), e.eventId()));
    }

    @Override
    public Mono<Integer> updateLu(UUID id, Collection<UUID> destinataires) {
        return repository.updateLu(id, destinataires);
    }
}
