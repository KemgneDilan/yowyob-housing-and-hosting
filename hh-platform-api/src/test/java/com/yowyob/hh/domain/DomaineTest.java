package com.yowyob.hh.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import com.yowyob.hh.domain.enums.TypeHebergement;
import com.yowyob.hh.domain.exception.BusinessRuleException;
import com.yowyob.hh.domain.model.Charges;
import com.yowyob.hh.domain.model.Hebergement;
import com.yowyob.hh.domain.model.Localisation;
import com.yowyob.hh.domain.model.MaisonEntiere;
import com.yowyob.hh.domain.model.Periode;
import com.yowyob.hh.domain.service.AmortissementStrategy;

/** Règles du domaine, sans Spring ni base. */
class DomaineTest {

    private static final LocalDate J = LocalDate.of(2027, 1, 10);

    @Test
    void periode_departExclu_etChevauchement() {
        Periode p = new Periode(J, J.plusDays(3));
        assertThat(p.nbNuits()).isEqualTo(3);
        assertThat(p.contient(J.plusDays(2))).isTrue();
        assertThat(p.contient(J.plusDays(3))).as("le jour du départ n'est pas une nuit (RG-02)").isFalse();
        assertThat(p.chevauche(new Periode(J.plusDays(3), J.plusDays(5)))).isFalse();
        assertThat(p.chevauche(new Periode(J.plusDays(2), J.plusDays(5)))).isTrue();
    }

    @Test
    void periode_departAvantArrivee_refusee() {
        assertThatThrownBy(() -> new Periode(J, J)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void charges_contributionBase_estAmortieSurLesNuitsOuvrables() {
        Charges c = new Charges(new BigDecimal("15000"), new BigDecimal("20000"), new BigDecimal("10000"),
                new BigDecimal("15000"), 20);
        assertThat(c.contributionBase()).isEqualByComparingTo("3000.00");
        assertThatThrownBy(() -> new Charges(null, null, null, null, 0)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void amortissement_participationEgaleBaseFoisNuits() {
        Hebergement h = Hebergement.nouveau(TypeHebergement.MAISON_ENTIERE, UUID.randomUUID(), "HEB-1", 4, null,
                Localisation.vide(), List.of(), new Charges(new BigDecimal("60000"), null, null, null, 20));
        assertThat(h).isInstanceOf(MaisonEntiere.class);
        assertThat(new AmortissementStrategy().calculerParticipation(h, new Periode(J, J.plusDays(3)), List.of()))
                .isEqualByComparingTo("9000.00");
    }

    @Test
    void chambreHotel_reserveeALaV1() {
        assertThatThrownBy(() -> Hebergement.nouveau(TypeHebergement.CHAMBRE_HOTEL, UUID.randomUUID(), "H", 2, null,
                null, List.of(), null)).isInstanceOf(BusinessRuleException.class).hasMessageContaining("V1");
    }

    @Test
    void positionPublique_neRevelePasLaPositionExacte() {
        Localisation l = new Localisation("Douala", "Bonapriso", null, 4.031123, 9.696677);
        Localisation.Position pub = l.positionPublique();
        assertThat(pub.latitude()).isNotEqualTo(l.latitude());
        assertThat(Math.abs(pub.latitude() - l.latitude())).isLessThan(0.003);
        assertThat(l.positionArrondie(2).latitude()).isEqualTo(4.03);
    }
}
