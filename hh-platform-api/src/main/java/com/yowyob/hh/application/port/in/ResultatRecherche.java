package com.yowyob.hh.application.port.in;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import com.yowyob.hh.domain.model.Localisation;

public record ResultatRecherche(List<AnnonceTrouvee> resultats, int page, int taille, long total) {

    /** Jamais d'adresse exacte : position publique (≈ 330 m) seulement (RG-13). */
    public record AnnonceTrouvee(UUID annonceId, UUID hebergementId, String titre, String type, int capaciteMax,
            String ville, String quartier, Localisation.Position positionPublique, BigDecimal contributionBase,
            BigDecimal participationEstimee, String nature, String mentionLegale, String photoPrincipale,
            Double distanceKm) {
    }
}
