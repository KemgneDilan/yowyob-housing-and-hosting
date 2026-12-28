package com.yowyob.hh.domain.event;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Événement publié après validation d'une transaction. {@code cle} ordonne les événements d'un
 * même hébergement sur une même partition ; {@code donnees} ne contient que des valeurs simples.
 */
public record EvenementDomaine(UUID eventId, TypeEvenement type, UUID agregatId, String cle,
        Map<String, Object> donnees, Instant occurredAt) {

    public EvenementDomaine {
        donnees = donnees == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(donnees));
    }

    public static EvenementDomaine de(TypeEvenement type, UUID agregatId, UUID cle, Map<String, Object> donnees) {
        return new EvenementDomaine(UUID.randomUUID(), type, agregatId, cle == null ? null : cle.toString(),
                donnees, Instant.now());
    }

    public String texte(String champ) {
        Object v = donnees.get(champ);
        return v == null ? null : v.toString();
    }

    public UUID uuid(String champ) {
        String v = texte(champ);
        return v == null || v.isBlank() ? null : UUID.fromString(v);
    }
}
