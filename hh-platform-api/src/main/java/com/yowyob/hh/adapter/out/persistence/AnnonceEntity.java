package com.yowyob.hh.adapter.out.persistence;

import io.r2dbc.postgresql.codec.Json;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("annonce")
public record AnnonceEntity(@Id UUID id, String reference, UUID proprietaireBaId, String titre, String description,
        String statut, Boolean exifPurged, Json photoRefs, Json reglesDeVie, String motifModeration,
        Instant createdAt, Instant updatedAt) {
}
