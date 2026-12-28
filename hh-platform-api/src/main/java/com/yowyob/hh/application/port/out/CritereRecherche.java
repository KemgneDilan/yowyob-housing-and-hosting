package com.yowyob.hh.application.port.out;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Critères de recherche (UC1). Tous facultatifs sauf la période et la pagination. */
public record CritereRecherche(String ville, Double latitude, Double longitude, Double rayonKm, LocalDate arrivee,
        LocalDate depart, int nbPersonnes, BigDecimal budgetMax, String type, int limit, int offset) {
}
