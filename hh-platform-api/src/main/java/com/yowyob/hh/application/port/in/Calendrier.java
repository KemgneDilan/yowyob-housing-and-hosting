package com.yowyob.hh.application.port.in;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

public record Calendrier(UUID hebergementId, YearMonth mois, List<JourDispo> jours) {

    public enum EtatJour { LIBRE, RESERVE, MAINTENANCE, USAGE_PERSONNEL }

    public record JourDispo(LocalDate date, EtatJour etat) {
    }
}
