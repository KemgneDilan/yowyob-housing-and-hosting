package com.yowyob.hh.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import com.yowyob.hh.domain.model.Equipement;

public record EquipementDto(@NotBlank String nom, String categorie) {

    public Equipement toDomain() {
        return new Equipement(nom, categorie);
    }
}
