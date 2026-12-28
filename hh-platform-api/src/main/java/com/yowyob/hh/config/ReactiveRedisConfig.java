package com.yowyob.hh.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.connection.ReactiveRedisConnectionFactory;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.data.redis.serializer.RedisSerializationContext;

/**
 * Redis réactif via Lettuce (client par défaut de spring-boot-starter-data-redis-reactive ; Jedis
 * n'est pas sur le classpath). Clés et valeurs en texte : les objets sont sérialisés en JSON par
 * les adaptateurs (cache, idempotence, verrou).
 */
@Configuration
public class ReactiveRedisConfig {

    /** Prioritaire sur le ReactiveStringRedisTemplate auto-configuré (même type). */
    @Bean
    @Primary
    public ReactiveRedisTemplate<String, String> reactiveRedisTemplate(ReactiveRedisConnectionFactory factory) {
        return new ReactiveRedisTemplate<>(factory, RedisSerializationContext.string());
    }
}
