package com.yowyob.hh.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import com.yowyob.hh.domain.exception.BusinessRuleException;

/**
 * Charges réelles du logement sur une période de référence (en XAF), et nombre de nuits ouvrables
 * sur lesquelles on les répartit. La contribution de base en découle : c'est une participation aux
 * frais, jamais une rémunération (ARCHITECTURE_CONTRACT §3).
 */
public record Charges(BigDecimal eau, BigDecimal electricite, BigDecimal internet, BigDecimal menage,
        int nuitsOuvrables) {

    public Charges {
        eau = positif(eau, "eau");
        electricite = positif(electricite, "électricité");
        internet = positif(internet, "internet");
        menage = positif(menage, "ménage");
        if (nuitsOuvrables < 1) {
            throw new BusinessRuleException("Le nombre de nuits ouvrables doit être au moins 1.");
        }
    }

    public static Charges aucune() {
        return new Charges(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, 30);
    }

    public BigDecimal total() {
        return eau.add(electricite).add(internet).add(menage);
    }

    /** (eau + électricité + internet + ménage) / nuits ouvrables, arrondi au centime (demi supérieur). */
    public BigDecimal contributionBase() {
        return total().divide(BigDecimal.valueOf(nuitsOuvrables), 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal positif(BigDecimal valeur, String nom) {
        BigDecimal v = valeur == null ? BigDecimal.ZERO : valeur;
        if (v.signum() < 0) {
            throw new BusinessRuleException("La charge « " + nom + " » ne peut pas être négative.");
        }
        return v.setScale(2, RoundingMode.HALF_UP);
    }
}
