package com.yowyob.hh.application.port.out;

import java.time.Duration;
import reactor.core.publisher.Mono;

/** Cache clé/valeur (Redis). Les objets sont sérialisés en JSON par l'adaptateur. */
public interface Cache {
    <T> Mono<T> get(String key, Class<T> type);

    <T> Mono<Boolean> setex(String key, Duration ttl, T value);

    /** SET NX avec durée de vie : vrai si la clé n'existait pas (idempotence, I8). */
    Mono<Boolean> setIfAbsent(String key, String value, Duration ttl);

    Mono<String> getRaw(String key);

    Mono<Boolean> setRaw(String key, String value, Duration ttl);

    Mono<Void> evict(String... keys);
}
