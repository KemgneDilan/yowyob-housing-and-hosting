package com.yowyob.hh.adapter.in.web.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import com.yowyob.hh.domain.model.Charges;
import com.yowyob.hh.domain.model.Equipement;
import com.yowyob.hh.domain.model.Hebergement;
import com.yowyob.hh.domain.model.HebergementDonnees;
import com.yowyob.hh.domain.model.Localisation;

/** Vue PROPRIÉTAIRE d'un hébergement (localisation exacte comprise). */
public record HebergementResponse(UUID id, String reference, String type, int capaciteMax, UUID adresseId,
        Localisation localisation, List<Equipement> equipements, Charges charges, BigDecimal contributionBase,
        String statut, Instant createdAt, Instant updatedAt) {

    public static HebergementResponse from(Hebergement h) {
        HebergementDonnees d = h.donnees();
        return new HebergementResponse(d.id(), d.reference(), h.type().name(), d.capaciteMax(), d.adresseId(),
                d.localisation(), d.equipements(), d.charges(), d.contributionBase(), d.statut().name(),
                d.createdAt(), d.updatedAt());
    }
}
