package com.yowyob.hh.adapter.out.cache;

import java.time.Duration;
import java.util.Arrays;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;
import com.yowyob.hh.application.port.out.Cache;

/** Cache Redis réactif (Lettuce) ; les objets sont stockés en JSON. */
@Component
public class RedisCache implements Cache {

    private final ReactiveRedisTemplate<String, String> redis;
    private final JsonMapper mapper;

    public RedisCache(ReactiveRedisTemplate<String, String> redis, JsonMapper mapper) {
        this.redis = redis;
        this.mapper = mapper;
    }

    @Override
    public <T> Mono<T> get(String key, Class<T> type) {
        return redis.opsForValue().get(key).map(json -> mapper.readValue(json, type));
    }

    @Override
    public <T> Mono<Boolean> setex(String key, Duration ttl, T value) {
        return Mono.fromCallable(() -> mapper.writeValueAsString(value))
                .flatMap(json -> redis.opsForValue().set(key, json, ttl));
    }

    @Override
    public Mono<Boolean> setIfAbsent(String key, String value, Duration ttl) {
        return redis.opsForValue().setIfAbsent(key, value, ttl);
    }

    @Override
    public Mono<String> getRaw(String key) {
        return redis.opsForValue().get(key);
    }

    @Override
    public Mono<Boolean> setRaw(String key, String value, Duration ttl) {
        return redis.opsForValue().set(key, value, ttl);
    }

    @Override
    public Mono<Void> evict(String... keys) {
        return keys.length == 0 ? Mono.empty() : redis.delete(Arrays.asList(keys).toArray(String[]::new)).then();
    }
}
