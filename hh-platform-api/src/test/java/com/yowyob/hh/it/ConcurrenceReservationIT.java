package com.yowyob.hh.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

/** I1 — 50 demandes simultanées, mêmes dates, même hébergement : une seule gagne, aucune erreur 5xx. */
class ConcurrenceReservationIT extends AbstractIT {

    @Test
    void cinquanteDemandesSimultanees_uneSeuleGagnante() throws Exception {
        UUID heb = hebergementPublie();
        LocalDate arrivee = LocalDate.now().plusDays(10);
        String corps = demande(heb, arrivee, arrivee.plusDays(3));
        List<String> jetons = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            jetons.add(jeton(UUID.randomUUID(), List.of()));
        }
        CountDownLatch depart = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(50);
        List<Future<Integer>> statuts = new ArrayList<>();
        for (String j : jetons) {
            statuts.add(pool.submit(() -> {
                depart.await();
                HttpResponse<String> r = appel("POST", "/api/reservations", j, corps,
                        "Idempotency-Key", UUID.randomUUID().toString());
                return r.statusCode();
            }));
        }
        depart.countDown();
        List<Integer> codes = new ArrayList<>();
        for (Future<Integer> f : statuts) {
            codes.add(f.get());
        }
        pool.shutdown();

        assertThat(codes).filteredOn(c -> c == 201).hasSize(1);
        assertThat(codes).filteredOn(c -> c == 409).hasSize(49);
        assertThat(codes).noneMatch(c -> c >= 500);
        Long enBase = db.sql("SELECT count(*) AS n FROM reservation WHERE hebergement_id = :h").bind("h", heb)
                .map(row -> row.get("n", Long.class)).one().block();
        assertThat(enBase).isEqualTo(1L);
    }
}
