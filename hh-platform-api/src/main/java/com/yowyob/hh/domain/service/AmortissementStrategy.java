package com.yowyob.hh.domain.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import com.yowyob.hh.domain.model.Hebergement;
import com.yowyob.hh.domain.model.Periode;
import com.yowyob.hh.domain.model.RegleContribution;

/**
 * Stratégie V0 : les charges sont amorties sur les nuits ouvrables (contribution de base), et la
 * participation vaut contribution de base × nombre de nuits. Les règles de saison, long séjour et
 * promotion sont reçues mais pas appliquées en V0 : une participation aux frais ne doit pas dépasser
 * les charges réelles, et leur effet sera porté par une autre stratégie.
 */
public class AmortissementStrategy implements ContributionFraisStrategy {

    @Override
    public BigDecimal calculerParticipation(Hebergement hebergement, Periode periode, List<RegleContribution> regles) {
        return hebergement.contributionBase()
                .multiply(BigDecimal.valueOf(periode.nbNuits()))
                .setScale(2, RoundingMode.HALF_UP);
    }
}
