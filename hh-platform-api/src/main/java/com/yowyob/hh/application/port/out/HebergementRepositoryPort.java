package com.yowyob.hh.application.port.out;

import java.math.BigDecimal;
import java.util.UUID;
import com.yowyob.hh.domain.enums.StatutHebergement;
import com.yowyob.hh.domain.model.Charges;
import com.yowyob.hh.domain.model.Hebergement;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface HebergementRepositoryPort {
    Mono<Hebergement> save(Hebergement hebergement);

    Mono<Hebergement> findById(UUID id);

    Flux<Hebergement> findByProprietaireId(UUID businessActorId);

    /** Écrit tout le contenu modifiable (capacité, type, localisation, équipements). */
    Mono<Integer> update(Hebergement hebergement);

    Mono<Integer> updateCapacite(UUID id, int capacite);

    Mono<Integer> updateCharges(UUID id, Charges charges, BigDecimal contributionBase);

    /** Transition conditionnelle : 0 ligne si le statut courant n'est pas {@code attendu}. */
    Mono<Integer> updateStatut(UUID id, StatutHebergement attendu, StatutHebergement nouveau);

    /** UC1 : hébergements publiés et libres sur la période, avec pagination. */
    Mono<PageRecherche> searchByCriteria(CritereRecherche critere);
}
