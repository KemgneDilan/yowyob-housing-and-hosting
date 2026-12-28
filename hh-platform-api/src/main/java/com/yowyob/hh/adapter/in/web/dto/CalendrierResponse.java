package com.yowyob.hh.adapter.in.web.dto;

import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import com.yowyob.hh.application.port.in.Calendrier;

/** États : LIBRE, RESERVE, MAINTENANCE, USAGE_PERSONNEL. Aucun détail des réservations. */
public record CalendrierResponse(UUID hebergementId, YearMonth mois, List<Calendrier.JourDispo> jours) {

    public static CalendrierResponse from(Calendrier c) {
        return new CalendrierResponse(c.hebergementId(), c.mois(), c.jours());
    }
}
