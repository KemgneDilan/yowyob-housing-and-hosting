package com.yowyob.hh.adapter.out.persistence;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** La période est stockée en dates ; la colonne DATERANGE {@code periode} est générée par la base. */
@Table("blocage")
public record BlocageEntity(@Id UUID id, String reference, UUID hebergementId, LocalDate dateDebut,
        LocalDate dateFin, String type, String statut, Instant createdAt, Instant termineeAt) {
}
