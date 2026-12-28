package com.yowyob.hh.adapter.in.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import com.yowyob.hh.application.port.in.ModifierHebergementUseCase.MiseAJourHebergement;

/** UC23 — tous les champs sont facultatifs (null = inchangé). */
public record HebergementUpdateRequest(@Min(1) Integer capaciteMax, List<@Valid EquipementDto> equipements,
        UUID adresseId, String ville, String quartier, String pointRepere,
        @DecimalMin("-90") @DecimalMax("90") Double latitude,
        @DecimalMin("-180") @DecimalMax("180") Double longitude,
        @PositiveOrZero BigDecimal chargesEau, @PositiveOrZero BigDecimal chargesElectricite,
        @PositiveOrZero BigDecimal chargesInternet, @PositiveOrZero BigDecimal chargesMenage,
        @Min(1) Integer nuitsOuvrables) {

    public MiseAJourHebergement toCommande() {
        return new MiseAJourHebergement(capaciteMax,
                equipements == null ? null : equipements.stream().map(EquipementDto::toDomain).toList(),
                adresseId, ville, quartier, pointRepere, latitude, longitude, chargesEau, chargesElectricite,
                chargesInternet, chargesMenage, nuitsOuvrables);
    }
}
