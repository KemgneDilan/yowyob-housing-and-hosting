package com.yowyob.hh.application.port.in;

import java.time.LocalDate;
import java.util.UUID;

public record DemandeReservation(UUID hebergementId, UUID annonceId, LocalDate dateArrivee, LocalDate dateDepart,
        int nbPersonnes, String idempotencyKey) {
}
