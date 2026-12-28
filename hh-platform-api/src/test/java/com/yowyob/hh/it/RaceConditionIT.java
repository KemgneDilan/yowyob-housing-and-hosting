package com.yowyob.hh.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import com.yowyob.hh.application.port.in.CycleReservationUseCase;

/**
 * Acceptation (UC8) et expiration (UC17) lancées ensemble à l'échéance d'une demande : une seule
 * l'emporte, jamais les deux (pas d'état « confirmée ET expirée »), et la réponse HTTP dit vrai.
 */
class RaceConditionIT extends AbstractIT {

    @Autowired
    CycleReservationUseCase cycle;

    @RepeatedTest(10)
    void accepterContreExpirer_unSeulGagnant() throws Exception {
        UUID heb = hebergementPublie();
        UUID res = UUID.randomUUID();
        Instant echeance = Instant.now().plusMillis(400);
        LocalDate arrivee = LocalDate.now().plusDays(15);
        db.sql("INSERT INTO reservation (id, hebergement_id, invite_actor_id, date_arrivee, date_depart, nb_personnes, "
                        + "statut, date_limite, participation) VALUES (:id, :h, :i, :a, :d, 2, 'EN_ATTENTE', :lim, 6000)")
                .bind("id", res).bind("h", heb).bind("i", UUID.randomUUID()).bind("a", arrivee)
                .bind("d", arrivee.plusDays(2)).bind("lim", echeance).then().block();

        CountDownLatch top = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Future<Integer> accepte = pool.submit(() -> {
            top.await();
            return appel("POST", "/api/reservations/" + res + "/accepter", JETON_HOTE, null).statusCode();
        });
        Future<Integer> expire = pool.submit(() -> {
            top.await();
            return cycle.expirerLot(100).block();
        });
        long attente = Duration.between(Instant.now(), echeance).toMillis();
        if (attente > 0) {
            Thread.sleep(attente);
        }
        top.countDown();
        int codeAcceptation = accepte.get();
        expire.get();
        pool.shutdown();
        // Si l'acceptation a perdu la course mais que l'expiration n'était pas encore passée, un second
        // passage de l'horloge doit l'expirer : on attend un état final.
        cycle.expirerLot(100).block();

        String statut = db.sql("SELECT statut FROM reservation WHERE id = :id").bind("id", res)
                .map(row -> row.get("statut", String.class)).one().block();
        assertThat(statut).isIn("CONFIRMEE", "EXPIREE");
        if (codeAcceptation == 200) {
            assertThat(statut).isEqualTo("CONFIRMEE");
        } else {
            assertThat(codeAcceptation).isEqualTo(409);
            assertThat(statut).isEqualTo("EXPIREE");
        }
    }
}
