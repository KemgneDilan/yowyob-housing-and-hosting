package com.yowyob.hh.adapter.out.persistence;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.relational.core.mapping.Table;

/** Table de liaison à clé composite : manipulée par SQL explicite (AnnonceHebergementRepository). */
@Table("annonce_hebergement")
public record AnnonceHebergementEntity(UUID annonceId, UUID hebergementId, Instant createdAt) {
}
