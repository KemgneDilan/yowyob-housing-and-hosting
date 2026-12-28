package com.yowyob.hh.adapter.in.web.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import com.yowyob.hh.domain.model.Charges;

/** UC13 — charges réelles (XAF) et nuits ouvrables sur lesquelles les répartir. */
public record ChargeRequest(@NotNull @PositiveOrZero BigDecimal eau, @NotNull @PositiveOrZero BigDecimal electricite,
        @NotNull @PositiveOrZero BigDecimal internet, @NotNull @PositiveOrZero BigDecimal menage,
        @Min(1) int nuitsOuvrables) {

    public Charges toDomain() {
        return new Charges(eau, electricite, internet, menage, nuitsOuvrables);
    }
}
