package com.yowyob.hh.adapter.in.scheduler;

import java.time.Duration;
import java.util.function.IntFunction;
import org.slf4j.Logger;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.out.DistributedLock;

/**
 * Boucle commune des tâches planifiées : verrou Redis (une seule réplique à la fois), puis au plus
 * 100 lots de 100, en s'arrêtant au premier lot incomplet. Le verrou est toujours relâché.
 */
final class LotsReservation {

    static final int TAILLE_LOT = 100;
    static final int MAX_LOTS = 100;
    static final Duration TTL_VERROU = Duration.ofSeconds(120);

    private LotsReservation() {
    }

    static Mono<Integer> executer(DistributedLock lock, String nom, IntFunction<Mono<Integer>> lot, Logger logger) {
        return lock.tryLock(nom, TTL_VERROU)
                .onErrorResume(e -> {
                    logger.warn("Verrou {} indisponible (Redis) : tâche sautée ({})", nom, e.toString());
                    return Mono.just(false);
                })
                .flatMap(pris -> !pris ? Mono.just(0)
                        : Flux.range(0, MAX_LOTS)
                                .concatMap(i -> lot.apply(TAILLE_LOT))
                                .takeUntil(n -> n < TAILLE_LOT)
                                .reduce(0, Integer::sum)
                                .flatMap(total -> lock.unlock(nom).onErrorResume(e -> Mono.empty()).thenReturn(total))
                                .onErrorResume(e -> lock.unlock(nom).onErrorResume(x -> Mono.empty())
                                        .then(Mono.error(e))));
    }
}
