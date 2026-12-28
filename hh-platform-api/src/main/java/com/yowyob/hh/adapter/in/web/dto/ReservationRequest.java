package com.yowyob.hh.adapter.in.web.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

/**
 * UC4. La clé d'idempotence peut venir du corps ({@code idempotencyKey}) ou de l'en-tête
 * {@code Idempotency-Key} (convention HTTP) ; l'une des deux est obligatoire.
 */
public record ReservationRequest(@NotNull UUID hebergementId, UUID annonceId, @NotNull LocalDate dateArrivee,
        @NotNull LocalDate dateDepart, @Min(1) int nbPersonnes, String idempotencyKey) {
}
