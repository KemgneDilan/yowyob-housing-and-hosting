package com.yowyob.hh.application.port.out;

import java.util.UUID;
import com.yowyob.hh.domain.enums.TypeBlocage;
import com.yowyob.hh.domain.model.Blocage;
import com.yowyob.hh.domain.model.Periode;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface BlocageRepositoryPort {
    Mono<Blocage> save(Blocage blocage);

    Mono<Blocage> findById(UUID id);

    /** Blocages actifs qui touchent la période (calendrier) ; tous si période nulle. */
    Flux<Blocage> findActifsByHebergement(UUID hebergementId, Periode periode);

    Flux<Blocage> findActifByHebergementAndType(UUID hebergementId, TypeBlocage type);

    /** ACTIF → TERMINE ; 0 ligne si déjà terminé. */
    Mono<Integer> terminer(UUID id);
}
