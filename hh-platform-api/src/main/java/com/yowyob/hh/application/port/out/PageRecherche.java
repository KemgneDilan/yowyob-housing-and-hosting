package com.yowyob.hh.application.port.out;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record PageRecherche(List<Ligne> lignes, long total) {

    /** Une annonce publiée et son hébergement, tels que la recherche les remonte (sans adresse exacte). */
    public record Ligne(UUID annonceId, UUID hebergementId, String titre, String type, int capaciteMax,
            String ville, String quartier, Double latitude, Double longitude, BigDecimal contributionBase,
            String photoPrincipale, Double distanceKm) {
    }
}
