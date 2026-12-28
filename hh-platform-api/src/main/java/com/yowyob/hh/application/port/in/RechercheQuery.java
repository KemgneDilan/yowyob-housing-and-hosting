package com.yowyob.hh.application.port.in;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RechercheQuery(String ville, Double latitude, Double longitude, Double rayonKm, LocalDate arrivee,
        LocalDate depart, int nbPersonnes, BigDecimal budgetMax, String type, int page, int taille) {
}
