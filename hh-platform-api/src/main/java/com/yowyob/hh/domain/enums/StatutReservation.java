package com.yowyob.hh.domain.enums;

import java.util.EnumSet;
import java.util.Set;

public enum StatutReservation {
    EN_ATTENTE, CONFIRMEE, REFUSEE, EXPIREE, ANNULEE_INVITE, ANNULEE_HOTE, TERMINEE;

    /** Statuts qui occupent le calendrier (même liste que la contrainte EXCLUDE no_overlap_res). */
    public static final Set<StatutReservation> OCCUPANTS = EnumSet.of(EN_ATTENTE, CONFIRMEE, TERMINEE);

    public boolean occupe() {
        return OCCUPANTS.contains(this);
    }
}
