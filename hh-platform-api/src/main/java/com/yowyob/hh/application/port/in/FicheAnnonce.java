package com.yowyob.hh.application.port.in;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import com.yowyob.hh.domain.model.Equipement;
import com.yowyob.hh.domain.model.Localisation;
import com.yowyob.hh.domain.model.RegleContribution;

public record FicheAnnonce(UUID annonceId, String reference, String titre, String description, String statut,
        List<String> photoRefs, List<String> reglesDeVie, HebergementPublic hebergement,
        List<RegleContribution> reglesContribution, long nbNuits, BigDecimal participationEstimee, String nature,
        String mentionLegale) {

    /** Vue publique : ni adresse, ni coordonnées exactes, ni propriétaire. */
    public record HebergementPublic(UUID id, String type, int capaciteMax, List<Equipement> equipements, String ville,
            String quartier, Localisation.Position positionPublique, BigDecimal contributionBase) {
    }
}
