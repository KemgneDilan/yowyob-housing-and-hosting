package com.yowyob.hh.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.yowyob.hh.domain.service.AmortissementStrategy;
import com.yowyob.hh.domain.service.ContributionFraisStrategy;

/** Le domaine ne dépend pas de Spring : ses services sont déclarés ici. */
@Configuration
public class DomainConfig {

    /** Stratégie de contribution V0 (une autre implémentation pourra la remplacer sans toucher aux services). */
    @Bean
    public ContributionFraisStrategy contributionFraisStrategy() {
        return new AmortissementStrategy();
    }
}
