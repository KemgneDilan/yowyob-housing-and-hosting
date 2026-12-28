package com.yowyob.hh.application.port.out;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import com.yowyob.hh.domain.model.RegleContribution;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ContributionRepositoryPort {
    Flux<RegleContribution> saveAll(List<RegleContribution> regles);

    Flux<RegleContribution> findByAnnonceId(UUID annonceId);

    Flux<RegleContribution> findApplicable(UUID annonceId, LocalDate jour);

    Mono<Void> deleteByAnnonceId(UUID annonceId);
}
