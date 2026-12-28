package com.yowyob.hh.domain.model;

import java.time.Instant;
import java.util.UUID;

/**
 * Notification in-app. {@code destinataireId} est l'actorId d'un invité ou le BusinessActor d'un
 * hôte ; {@code eventId} rend la création idempotente quand un événement Kafka est relu.
 */
public record Notification(UUID id, UUID destinataireId, String message, boolean lu, Instant dateCreation,
        UUID eventId) {

    public static Notification nouvelle(UUID destinataireId, String message, UUID eventId) {
        return new Notification(UUID.randomUUID(), destinataireId, message, false, Instant.now(), eventId);
    }
}
