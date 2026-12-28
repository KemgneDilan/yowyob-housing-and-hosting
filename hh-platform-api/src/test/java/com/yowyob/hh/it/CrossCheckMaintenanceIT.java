package com.yowyob.hh.it;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import reactor.test.StepVerifier;

/**
 * I1 — contrôles croisés en base : un blocage ne peut pas recouvrir une réservation active, ni
 * l'inverse (triggers trg_bloc_vs_res / trg_res_vs_bloc, SQLSTATE 23P01).
 */
class CrossCheckMaintenanceIT extends AbstractIT {

    @Test
    void blocageSurReservation_refuse() {
        UUID heb = hebergementPublie();
        LocalDate debut = LocalDate.now().plusDays(40);
        insererReservation(heb, debut, debut.plusDays(3)).block();

        StepVerifier.create(insererBlocage(heb, debut.plusDays(1), debut.plusDays(2)))
                .expectError(DataIntegrityViolationException.class)
                .verify();
    }

    @Test
    void reservationSurBlocage_refusee() {
        UUID heb = hebergementPublie();
        LocalDate debut = LocalDate.now().plusDays(50);
        insererBlocage(heb, debut, debut.plusDays(3)).block();

        StepVerifier.create(insererReservation(heb, debut.plusDays(2), debut.plusDays(5)))
                .expectError(DataIntegrityViolationException.class)
                .verify();
    }

    @Test
    void periodesContigues_acceptees() {
        UUID heb = hebergementPublie();
        LocalDate debut = LocalDate.now().plusDays(60);
        insererReservation(heb, debut, debut.plusDays(3)).block();
        // [debut+3, debut+4) commence le jour du départ : aucune nuit commune (RG-02).
        StepVerifier.create(insererBlocage(heb, debut.plusDays(3), debut.plusDays(4))).verifyComplete();
    }

    private reactor.core.publisher.Mono<Void> insererReservation(UUID heb, LocalDate a, LocalDate d) {
        return db.sql("INSERT INTO reservation (id, hebergement_id, invite_actor_id, date_arrivee, date_depart, "
                        + "nb_personnes, statut, date_limite, participation) "
                        + "VALUES (:id, :h, :i, :a, :d, 2, 'CONFIRMEE', NOW(), 9000)")
                .bind("id", UUID.randomUUID()).bind("h", heb).bind("i", UUID.randomUUID()).bind("a", a).bind("d", d)
                .then();
    }

    private reactor.core.publisher.Mono<Void> insererBlocage(UUID heb, LocalDate a, LocalDate d) {
        return db.sql("INSERT INTO blocage (id, hebergement_id, date_debut, date_fin, type) "
                        + "VALUES (:id, :h, :a, :d, 'MAINTENANCE')")
                .bind("id", UUID.randomUUID()).bind("h", heb).bind("a", a).bind("d", d).then();
    }
}
