package com.yowyob.hh.domain.model;

import com.yowyob.hh.domain.enums.TypeHebergement;

/** Logement entier, avec un hôte qui accueille. (V0) */
public final class MaisonEntiere extends Hebergement {

    public MaisonEntiere(HebergementDonnees donnees) {
        super(donnees);
    }

    @Override
    public TypeHebergement type() {
        return TypeHebergement.MAISON_ENTIERE;
    }

    @Override
    public MaisonEntiere avec(HebergementDonnees nouvelles) {
        return new MaisonEntiere(nouvelles);
    }
}
