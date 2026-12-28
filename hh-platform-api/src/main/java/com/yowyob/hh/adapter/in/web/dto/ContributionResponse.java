package com.yowyob.hh.adapter.in.web.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import com.yowyob.hh.domain.model.RegleContribution;

public record ContributionResponse(UUID id, String type, BigDecimal montantParNuit, LocalDate debut, LocalDate fin,
        int priorite) {

    public static ContributionResponse from(RegleContribution r) {
        return new ContributionResponse(r.id(), r.type().name(), r.montantParNuit(), r.debut(), r.fin(), r.priorite());
    }
}
