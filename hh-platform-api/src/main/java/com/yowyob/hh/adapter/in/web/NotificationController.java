package com.yowyob.hh.adapter.in.web;

import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import com.yowyob.hh.adapter.in.web.dto.NotificationPageResponse;
import com.yowyob.hh.application.port.in.Acteur;
import com.yowyob.hh.application.port.in.NotificationsUseCase;

/** UC7. */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationsUseCase notifications;

    public NotificationController(NotificationsUseCase notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    public Mono<ResponseEntity<NotificationPageResponse>> mes(@RequestParam(required = false) Boolean lu,
            @AuthenticationPrincipal Acteur acteur) {
        return notifications.mes(acteur, lu).map(p -> ResponseEntity.ok(NotificationPageResponse.from(p)));
    }

    @PatchMapping("/{id}/lire")
    public Mono<ResponseEntity<Void>> marquerLue(@PathVariable UUID id, @AuthenticationPrincipal Acteur acteur) {
        return notifications.marquerLue(id, acteur).thenReturn(ResponseEntity.ok().<Void>build());
    }
}
