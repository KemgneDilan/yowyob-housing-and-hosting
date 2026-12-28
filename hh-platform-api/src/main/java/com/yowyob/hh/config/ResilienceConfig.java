package com.yowyob.hh.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.yowyob.hh.adapter.out.kernel.KernelCircuitBreaker;

/**
 * Disjoncteur des appels Kernel, configuré à la main (resilience4j-spring-boot3 vise Spring Boot 3) :
 * fenêtre de 10 appels, ouverture à 50 % d'échecs (5 appels minimum), 30 s d'ouverture, 3 essais en
 * demi-ouverture. Les transitions sont journalisées.
 */
@Configuration
public class ResilienceConfig {

    private static final Logger LOGGER = LoggerFactory.getLogger(ResilienceConfig.class);

    @Bean
    public CircuitBreakerRegistry circuitBreakerRegistry() {
        return CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(30))
                .permittedNumberOfCallsInHalfOpenState(3)
                .recordException(KernelCircuitBreaker::estPanne)
                .build());
    }

    @Bean
    public CircuitBreaker kernelResilienceCircuitBreaker(CircuitBreakerRegistry registry) {
        CircuitBreaker cb = registry.circuitBreaker("kernel");
        cb.getEventPublisher().onStateTransition(e -> LOGGER.warn("Disjoncteur Kernel : {}", e.getStateTransition()));
        return cb;
    }
}
