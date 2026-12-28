package com.yowyob.hh.adapter.in.web.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import com.yowyob.hh.domain.model.Blocage;

public record BlocageResponse(UUID id, String reference, UUID hebergementId, LocalDate debut, LocalDate fin,
        String type, String statut, Instant createdAt, Instant termineeAt) {

    public static BlocageResponse from(Blocage b) {
        return new BlocageResponse(b.id(), b.reference(), b.hebergementId(), b.periode().arrivee(),
                b.periode().depart(), b.type().name(), b.statut().name(), b.createdAt(), b.termineeAt());
    }
}
