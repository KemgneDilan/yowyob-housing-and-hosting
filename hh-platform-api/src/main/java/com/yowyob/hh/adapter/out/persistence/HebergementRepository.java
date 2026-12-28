package com.yowyob.hh.adapter.out.persistence;

import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** La recherche géographique (ST_DWithin) est dans HebergementRepositoryAdapter (SQL dynamique). */
public interface HebergementRepository extends ReactiveCrudRepository<HebergementEntity, UUID> {

    Flux<HebergementEntity> findByProprietaireBaIdOrderByCreatedAtDesc(UUID proprietaireBaId);

    @Modifying
    @Query("UPDATE hebergement SET capacite_max = :capacite, updated_at = NOW() WHERE id = :id")
    Mono<Integer> updateCapacite(UUID id, int capacite);

    @Modifying
    @Query("UPDATE hebergement SET charges_eau = :eau, charges_electricite = :elec, charges_internet = :internet, "
            + "charges_menage = :menage, nuits_ouvrables = :nuits, contribution_base = :contributionBase, "
            + "updated_at = NOW() WHERE id = :id")
    Mono<Integer> updateCharges(UUID id, BigDecimal eau, BigDecimal elec, BigDecimal internet, BigDecimal menage,
            int nuits, BigDecimal contributionBase);

    @Modifying
    @Query("UPDATE hebergement SET statut = :nouveau, updated_at = NOW() WHERE id = :id AND statut = :attendu")
    Mono<Integer> updateStatut(UUID id, String attendu, String nouveau);
}
