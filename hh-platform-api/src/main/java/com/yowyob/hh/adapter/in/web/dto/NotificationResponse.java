package com.yowyob.hh.adapter.in.web.dto;

import java.time.Instant;
import java.util.UUID;
import com.yowyob.hh.domain.model.Notification;

public record NotificationResponse(UUID id, String message, boolean lu, Instant dateCreation) {

    public static NotificationResponse from(Notification n) {
        return new NotificationResponse(n.id(), n.message(), n.lu(), n.dateCreation());
    }
}
