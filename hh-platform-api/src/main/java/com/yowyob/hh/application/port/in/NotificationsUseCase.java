package com.yowyob.hh.application.port.in;

import java.util.UUID;
import reactor.core.publisher.Mono;

/** UC7 — Notifications de l'utilisateur (comme invité et comme hôte). */
public interface NotificationsUseCase {
    Mono<PageNotifications> mes(Acteur acteur, Boolean lu);

    Mono<Void> marquerLue(UUID notificationId, Acteur acteur);
}
