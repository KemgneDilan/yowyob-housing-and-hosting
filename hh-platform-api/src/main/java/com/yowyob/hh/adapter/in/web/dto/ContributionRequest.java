package com.yowyob.hh.adapter.in.web.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.LocalDate;
import com.yowyob.hh.application.port.in.ConfigurerContributionsUseCase.NouvelleRegle;
import com.yowyob.hh.domain.enums.TypeContribution;

public record ContributionRequest(@NotNull TypeContribution type, @NotNull @PositiveOrZero BigDecimal montantParNuit,
        LocalDate debut, LocalDate fin, int priorite) {

    public NouvelleRegle toCommande() {
        return new NouvelleRegle(type, montantParNuit, debut, fin, priorite);
    }
}
