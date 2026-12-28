package com.yowyob.hh.domain.service;

import java.math.BigDecimal;
import java.util.List;
import com.yowyob.hh.domain.model.Hebergement;
import com.yowyob.hh.domain.model.Periode;
import com.yowyob.hh.domain.model.RegleContribution;

/**
 * Calcul de la participation d'un invité aux charges d'un hébergement. Domaine pur : synchrone,
 * sans I/O (les règles sont chargées en amont par le service applicatif). Ne connaît que
 * {@link Hebergement} abstrait : vaut pour la V1 sans changement.
 */
public interface ContributionFraisStrategy {
    BigDecimal calculerParticipation(Hebergement hebergement, Periode periode, List<RegleContribution> regles);
}
