package com.yowyob.hh.application.port.in;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import reactor.core.publisher.Flux;
import com.yowyob.hh.domain.enums.TypeContribution;
import com.yowyob.hh.domain.model.RegleContribution;

/** UC13 — Remplacer les règles de contribution d'une annonce. */
public interface ConfigurerContributionsUseCase {
    Flux<RegleContribution> configurer(UUID annonceId, List<NouvelleRegle> regles, Acteur acteur);

    record NouvelleRegle(TypeContribution type, BigDecimal montantParNuit, LocalDate debut, LocalDate fin,
            int priorite) {
    }
}
