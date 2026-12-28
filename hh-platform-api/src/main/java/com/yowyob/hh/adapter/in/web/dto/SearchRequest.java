package com.yowyob.hh.adapter.in.web.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

/** UC1, en paramètres de requête : /api/search?ville=Douala&arrivee=…&depart=…&nbPersonnes=2 */
public record SearchRequest(String ville,
        @DecimalMin("-90") @DecimalMax("90") Double lat,
        @DecimalMin("-180") @DecimalMax("180") Double lng,
        @DecimalMin("0.1") @DecimalMax("100") Double rayonKm,
        @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate arrivee,
        @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate depart,
        @Min(1) Integer nbPersonnes,
        @PositiveOrZero BigDecimal budgetMax,
        String type,
        @Min(0) Integer page,
        @Min(1) Integer taille) {
}
