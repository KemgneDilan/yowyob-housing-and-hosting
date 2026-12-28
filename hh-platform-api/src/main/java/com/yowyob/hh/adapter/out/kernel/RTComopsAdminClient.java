package com.yowyob.hh.adapter.out.kernel;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.out.AdminClient;

/** Adaptateur administration-core, bâti sur le client généré {@link AdministrationKernelClient}. */
@Component
@ConditionalOnProperty(name = "hh.kernel.stub-enabled", havingValue = "false", matchIfMissing = true)
public class RTComopsAdminClient implements AdminClient {

    private final AdministrationKernelClient client;
    private final KernelCircuitBreaker circuitBreaker;
    private final KernelReponse reponse;

    public RTComopsAdminClient(AdministrationKernelClient client, KernelCircuitBreaker circuitBreaker,
            KernelReponse reponse) {
        this.client = client;
        this.circuitBreaker = circuitBreaker;
        this.reponse = reponse;
    }

    @Override
    public Mono<String> consulterAudit(Map<String, String> filtres) {
        String query = filtres.entrySet().stream()
                .filter(e -> e.getValue() != null && !e.getValue().isBlank())
                .map(e -> enc(e.getKey()) + "=" + enc(e.getValue()))
                .collect(Collectors.joining("&"));
        return circuitBreaker.call(client.get("/audit" + (query.isEmpty() ? "" : "?" + query)))
                .map(r -> reponse.json(reponse.data(r)));
    }

    /** Gouvernance : {@code POST /api/administration/governance/business-actors/{id}} {action: APPROVE}. */
    @Override
    public Mono<Void> approuverBA(UUID businessActorId) {
        return circuitBreaker.call(client.post("/governance/business-actors/" + businessActorId,
                Map.of("action", "APPROVE", "reason", "Première annonce validée par la modération H&H"))).then();
    }

    private static String enc(String v) {
        return URLEncoder.encode(v, StandardCharsets.UTF_8);
    }
}
