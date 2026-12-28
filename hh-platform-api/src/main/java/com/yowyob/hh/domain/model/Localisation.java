package com.yowyob.hh.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import com.yowyob.hh.domain.exception.BusinessRuleException;

/**
 * Localisation lisible (ville, quartier, point de repère — usage camerounais) et position GPS
 * exacte. La position exacte n'est révélée qu'après confirmation (RG-13) : partout ailleurs on
 * expose {@link #positionPublique} ou {@link #positionArrondie}.
 */
public record Localisation(String ville, String quartier, String pointRepere, Double latitude, Double longitude) {

    /** Pas de la grille publique : 0,003° ≈ 330 m (RG-13 : position approximative, environ 300 m). */
    private static final double GRILLE_PUBLIQUE = 0.003;

    public Localisation {
        if ((latitude == null) != (longitude == null)) {
            throw new BusinessRuleException("Latitude et longitude vont ensemble.");
        }
        if (latitude != null && (latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180)) {
            throw new BusinessRuleException("Coordonnées GPS invalides.");
        }
    }

    public static Localisation vide() {
        return new Localisation(null, null, null, null, null);
    }

    public boolean aDesCoordonnees() {
        return latitude != null;
    }

    /** Position ramenée au centre d'une maille d'environ 330 m : impossible d'en déduire l'adresse. */
    public Position positionPublique() {
        if (!aDesCoordonnees()) {
            return null;
        }
        return new Position(grille(latitude), grille(longitude));
    }

    /** Position arrondie à {@code decimales} chiffres (2 décimales ≈ 1 km). */
    public Position positionArrondie(int decimales) {
        if (!aDesCoordonnees()) {
            return null;
        }
        return new Position(arrondi(latitude, decimales), arrondi(longitude, decimales));
    }

    private static double grille(double valeur) {
        double maille = Math.floor(valeur / GRILLE_PUBLIQUE) * GRILLE_PUBLIQUE + GRILLE_PUBLIQUE / 2;
        return arrondi(maille, 4);
    }

    private static double arrondi(double valeur, int decimales) {
        return BigDecimal.valueOf(valeur).setScale(decimales, RoundingMode.HALF_UP).doubleValue();
    }

    public record Position(double latitude, double longitude) {
    }
}
