package com.yowyob.hh.adapter.in.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import com.yowyob.hh.application.port.in.CreationAnnonce;
import com.yowyob.hh.domain.enums.TypeHebergement;

/** UC10 — assistant « Hébergement + Annonce » (partie JSON ; les photos arrivent en multipart). */
public record CreationAnnonceRequest(@NotBlank @Size(max = 200) String titre, @Size(max = 5000) String description,
        List<String> reglesDeVie, @NotNull @Valid HebergementPart hebergement) {

    public record HebergementPart(@NotNull TypeHebergement type, @Min(1) int capaciteMax, UUID adresseId,
            String ville, String quartier, String pointRepere,
            @DecimalMin("-90") @DecimalMax("90") Double latitude,
            @DecimalMin("-180") @DecimalMax("180") Double longitude,
            List<@Valid EquipementDto> equipements,
            @PositiveOrZero BigDecimal chargesEau, @PositiveOrZero BigDecimal chargesElectricite,
            @PositiveOrZero BigDecimal chargesInternet, @PositiveOrZero BigDecimal chargesMenage,
            @Min(1) Integer nuitsOuvrables) {
    }

    public CreationAnnonce toCommande() {
        HebergementPart h = hebergement;
        return new CreationAnnonce(titre, description, reglesDeVie, new CreationAnnonce.HebergementPart(h.type(),
                h.capaciteMax(), h.adresseId(), h.ville(), h.quartier(), h.pointRepere(), h.latitude(), h.longitude(),
                h.equipements() == null ? List.of() : h.equipements().stream().map(EquipementDto::toDomain).toList(),
                h.chargesEau(), h.chargesElectricite(), h.chargesInternet(), h.chargesMenage(), h.nuitsOuvrables()));
    }
}
