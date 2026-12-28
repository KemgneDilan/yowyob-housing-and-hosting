package com.yowyob.hh.application.port.out;

import java.time.Duration;
import reactor.core.publisher.Mono;

/** Verrou partagé entre répliques (tâches planifiées). */
public interface DistributedLock {
    Mono<Boolean> tryLock(String key, Duration ttl);

    Mono<Void> unlock(String key);
}
