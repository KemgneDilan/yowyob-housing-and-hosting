package com.yowyob.hh.adapter.out.persistence;

import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface BlocageRepository extends ReactiveCrudRepository<BlocageEntity, UUID> {

    @Query("SELECT * FROM blocage WHERE hebergement_id = :hebergementId AND statut = 'ACTIF' ORDER BY date_debut")
    Flux<BlocageEntity> findActifsByHebergementId(UUID hebergementId);

    @Query("SELECT * FROM blocage WHERE hebergement_id = :hebergementId AND statut = 'ACTIF' "
            + "AND periode && daterange(:debut, :fin, '[)') ORDER BY date_debut")
    Flux<BlocageEntity> findActifsSurPeriode(UUID hebergementId, LocalDate debut, LocalDate fin);

    @Query("SELECT * FROM blocage WHERE hebergement_id = :hebergementId AND type = :type AND statut = 'ACTIF'")
    Flux<BlocageEntity> findActifByHebergementAndType(UUID hebergementId, String type);

    @Modifying
    @Query("UPDATE blocage SET statut = 'TERMINE', terminee_at = NOW() WHERE id = :id AND statut = 'ACTIF'")
    Mono<Integer> terminer(UUID id);
}
