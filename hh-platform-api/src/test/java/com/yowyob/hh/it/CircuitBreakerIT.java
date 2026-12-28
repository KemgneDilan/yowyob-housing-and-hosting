package com.yowyob.hh.it;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Kernel en panne (503) : chaque appel renvoie 503, le disjoncteur s'ouvre, puis l'API répond 503
 * immédiatement SANS solliciter le Kernel.
 */
class CircuitBreakerIT extends AbstractIT {

    @Autowired
    CircuitBreaker kernelResilienceCircuitBreaker;

    @AfterEach
    void refermer() {
        kernelResilienceCircuitBreaker.reset();
    }

    @Test
    void kernel503_disjoncteurOuvert_503SansAppel() {
        KERNEL.stubFor(get(urlPathEqualTo("/api/actors/me")).atPriority(0)
                .willReturn(aResponse().withStatus(503).withHeader("Content-Type", "application/json")
                        .withBody("{\"success\":false,\"errorCode\":\"SERVICE_UNAVAILABLE\"}")));
        // Un utilisateur jamais vu : rien en cache Redis, chaque requête interroge le Kernel.
        String jeton = jeton(UUID.randomUUID(), List.of());

        for (int i = 0; i < 6; i++) {
            assertThat(appel("GET", "/api/hebergements/mes-hebergements", jeton, null).statusCode()).isEqualTo(503);
        }
        assertThat(kernelResilienceCircuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        int avant = KERNEL.findAll(getRequestedFor(urlPathEqualTo("/api/actors/me"))).size();
        var r = appel("GET", "/api/hebergements/mes-hebergements", jeton, null);
        assertThat(r.statusCode()).isEqualTo(503);
        assertThat(r.body()).contains("disjoncteur");
        assertThat(KERNEL.findAll(getRequestedFor(urlPathEqualTo("/api/actors/me")))).hasSize(avant);
    }
}
