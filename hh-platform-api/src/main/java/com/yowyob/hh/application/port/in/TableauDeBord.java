package com.yowyob.hh.application.port.in;

import java.util.List;
import java.util.UUID;

public record TableauDeBord(List<MarqueurCarte> mapMarkers, List<LigneTableau> tableRows) {

    /** Coordonnées arrondies à 2 décimales (≈ 1 km). */
    public record MarqueurCarte(UUID hebergementId, double lat, double lng, String statut, boolean hasActiveAnnonce) {
    }

    public record LigneTableau(UUID hebergementId, String reference, String type, int capacite, String statut,
            boolean hasActiveAnnonce, UUID annonceId, String annonceStatut, List<String> actions) {
    }
}
