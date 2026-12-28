package com.yowyob.hh.application.port.out;

import java.util.Collection;
import java.util.UUID;
import com.yowyob.hh.domain.model.Notification;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface NotificationRepositoryPort {
    /** Insère, ou ignore si (eventId, destinataire) existe déjà. Renvoie vrai si insérée. */
    Mono<Boolean> save(Notification notification);

    Flux<Notification> findByDestinataires(Collection<UUID> destinataires);

    /** Marque lue une notification d'un des destinataires ; 0 si elle ne leur appartient pas. */
    Mono<Integer> updateLu(UUID id, Collection<UUID> destinataires);
}
