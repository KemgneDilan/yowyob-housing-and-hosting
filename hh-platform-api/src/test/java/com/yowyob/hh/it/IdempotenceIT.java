package com.yowyob.hh.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** I8 — la même clé d'idempotence rejouée 5 fois : une seule réservation, 5 réponses identiques (201). */
class IdempotenceIT extends AbstractIT {

    @Test
    void memeCleRejoueeCinqFois_uneSeuleLigne() {
        UUID heb = hebergementPublie();
        String invite = jeton(UUID.randomUUID(), List.of());
        LocalDate arrivee = LocalDate.now().plusDays(12);
        String corps = demande(heb, arrivee, arrivee.plusDays(2));
        String cle = "cle-" + UUID.randomUUID();

        Set<String> identifiants = new HashSet<>();
        for (int i = 0; i < 5; i++) {
            HttpResponse<String> r = appel("POST", "/api/reservations", invite, corps, "Idempotency-Key", cle);
            assertThat(r.statusCode()).isEqualTo(201);
            assertThat(r.body()).contains("\"nature\":\"PARTAGE_DE_FRAIS\"")
                    .contains("\"mentionLegale\":\"Participation aux charges du logement\"");
            assertThat(r.headers().firstValue("Idempotent-Replayed")).contains(i == 0 ? "false" : "true");
            identifiants.add(champ(r.body(), "reservationId"));
        }

        assertThat(identifiants).hasSize(1);
        Long enBase = db.sql("SELECT count(*) AS n FROM reservation WHERE hebergement_id = :h").bind("h", heb)
                .map(row -> row.get("n", Long.class)).one().block();
        assertThat(enBase).isEqualTo(1L);
    }

    @Test
    void memeCleAutreDemande_refusee() {
        UUID heb = hebergementPublie();
        String invite = jeton(UUID.randomUUID(), List.of());
        LocalDate arrivee = LocalDate.now().plusDays(25);
        String cle = "cle-" + UUID.randomUUID();

        assertThat(appel("POST", "/api/reservations", invite, demande(heb, arrivee, arrivee.plusDays(2)),
                "Idempotency-Key", cle).statusCode()).isEqualTo(201);
        HttpResponse<String> autre = appel("POST", "/api/reservations", invite,
                demande(heb, arrivee.plusDays(5), arrivee.plusDays(6)), "Idempotency-Key", cle);
        assertThat(autre.statusCode()).isEqualTo(422);
        assertThat(autre.body()).contains("autre demande");
    }
}
