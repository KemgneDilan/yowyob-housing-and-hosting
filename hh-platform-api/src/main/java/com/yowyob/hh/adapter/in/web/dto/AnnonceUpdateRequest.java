package com.yowyob.hh.adapter.in.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import com.yowyob.hh.application.port.in.ModifierAnnonceUseCase.MiseAJourAnnonce;
import com.yowyob.hh.domain.enums.TypeHebergement;

/** UC20 — tous les champs sont facultatifs (null = inchangé). */
public record AnnonceUpdateRequest(@Size(min = 1, max = 200) String titre, @Size(max = 5000) String description,
        List<@Valid EquipementDto> equipements, List<String> reglesDeVie, TypeHebergement type) {

    public MiseAJourAnnonce toCommande() {
        return new MiseAJourAnnonce(titre, description,
                equipements == null ? null : equipements.stream().map(EquipementDto::toDomain).toList(),
                reglesDeVie, type);
    }
}
