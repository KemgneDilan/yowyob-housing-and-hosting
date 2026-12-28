package com.yowyob.hh.domain.model;

import com.yowyob.hh.domain.enums.TypeHebergement;

/** Chambre chez l'habitant, avec des espaces partagés. (V0) */
public final class ChambreHotes extends Hebergement {

    public ChambreHotes(HebergementDonnees donnees) {
        super(donnees);
    }

    @Override
    public TypeHebergement type() {
        return TypeHebergement.CHAMBRE_HOTES;
    }

    @Override
    public ChambreHotes avec(HebergementDonnees nouvelles) {
        return new ChambreHotes(nouvelles);
    }
}
