package com.yowyob.hh.adapter.out.persistence;

import java.util.Collection;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface NotificationRepository extends ReactiveCrudRepository<NotificationEntity, UUID> {

    Flux<NotificationEntity> findByActorIdInOrderByDateCreationDesc(Collection<UUID> actorIds);

    /** Isolation : la notification n'est modifiée que si elle appartient à l'un des destinataires. */
    @Modifying
    @Query("UPDATE notification SET lu = TRUE WHERE id = :id AND actor_id IN (:actorIds)")
    Mono<Integer> updateLu(UUID id, Collection<UUID> actorIds);
}
