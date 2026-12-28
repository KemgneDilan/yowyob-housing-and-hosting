package com.yowyob.hh.adapter.out.persistence;

import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ContributionRepository extends ReactiveCrudRepository<ContributionEntity, UUID> {

    Flux<ContributionEntity> findByAnnonceIdOrderByPrioriteDesc(UUID annonceId);

    @Query("SELECT * FROM regle_contribution WHERE annonce_id = :annonceId "
            + "AND (debut IS NULL OR debut <= :jour) AND (fin IS NULL OR fin >= :jour) ORDER BY priorite DESC")
    Flux<ContributionEntity> findApplicable(UUID annonceId, LocalDate jour);

    @Modifying
    @Query("DELETE FROM regle_contribution WHERE annonce_id = :annonceId")
    Mono<Integer> deleteByAnnonceId(UUID annonceId);
}
