package com.yowyob.hh.adapter.out.cache;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.out.DistributedLock;

/**
 * Verrou distribué Redis : SET NX PX avec un jeton propre à l'instance. La libération compare le
 * jeton avant de supprimer (script Lua atomique) : une instance ne libère jamais le verrou d'une
 * autre, même si le sien a expiré entre-temps.
 */
@Component
public class RedisLock implements DistributedLock {

    private static final RedisScript<Long> LIBERER = RedisScript.of(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class);

    private final ReactiveRedisTemplate<String, String> redis;
    private final Map<String, String> jetons = new ConcurrentHashMap<>();

    public RedisLock(ReactiveRedisTemplate<String, String> redis) {
        this.redis = redis;
    }

    @Override
    public Mono<Boolean> tryLock(String key, Duration ttl) {
        String jeton = UUID.randomUUID().toString();
        return redis.opsForValue().setIfAbsent("lock:" + key, jeton, ttl)
                .doOnNext(pris -> {
                    if (pris) {
                        jetons.put(key, jeton);
                    }
                });
    }

    @Override
    public Mono<Void> unlock(String key) {
        String jeton = jetons.remove(key);
        if (jeton == null) {
            return Mono.empty();
        }
        return redis.execute(LIBERER, List.of("lock:" + key), List.of(jeton)).then();
    }
}
