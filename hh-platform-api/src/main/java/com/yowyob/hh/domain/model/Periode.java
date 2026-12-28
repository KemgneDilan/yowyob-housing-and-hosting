package com.yowyob.hh.domain.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import com.yowyob.hh.domain.exception.BusinessRuleException;

/**
 * Intervalle de nuits [arrivee, depart) : le jour du départ n'est pas une nuit occupée (RG-02).
 * C'est exactement la sémantique de {@code daterange(arrivee, depart, '[)')} en base.
 */
public record Periode(LocalDate arrivee, LocalDate depart) {

    public Periode {
        if (arrivee == null || depart == null) {
            throw new BusinessRuleException("Les dates d'arrivée et de départ sont obligatoires.");
        }
        if (!depart.isAfter(arrivee)) {
            throw new BusinessRuleException("Le départ doit être strictement après l'arrivée (RG-04).");
        }
    }

    public long nbNuits() {
        return ChronoUnit.DAYS.between(arrivee, depart);
    }

    public boolean chevauche(Periode autre) {
        return arrivee.isBefore(autre.depart) && autre.arrivee.isBefore(depart);
    }

    /** Vrai si la nuit du {@code jour} est dans la période. */
    public boolean contient(LocalDate jour) {
        return !jour.isBefore(arrivee) && jour.isBefore(depart);
    }

    @Override
    public String toString() {
        return "[" + arrivee + "," + depart + ")";
    }
}
