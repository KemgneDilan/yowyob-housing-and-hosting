package com.yowyob.hh.adapter.out.persistence;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("notification")
public record NotificationEntity(@Id UUID id, UUID actorId, String message, Boolean lu, Instant dateCreation,
        UUID eventId) {
}
