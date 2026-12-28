package com.yowyob.hh.adapter.out.kernel;

import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import com.yowyob.hh.application.port.out.SettingsClient;

/**
 * Adaptateur settings-core, bâti sur le client généré {@link SettingsKernelClient}. Les appelants
 * prévoient un repli local : une réponse inattendue donne simplement « vide ».
 */
@Component
@ConditionalOnProperty(name = "hh.kernel.stub-enabled", havingValue = "false", matchIfMissing = true)
public class RTComopsSettingsClient implements SettingsClient {

    private final SettingsKernelClient client;
    private final KernelCircuitBreaker circuitBreaker;
    private final KernelReponse reponse;

    public RTComopsSettingsClient(SettingsKernelClient client, KernelCircuitBreaker circuitBreaker,
            KernelReponse reponse) {
        this.client = client;
        this.circuitBreaker = circuitBreaker;
        this.reponse = reponse;
    }

    @Override
    public Mono<String> getParametre(String cle) {
        return circuitBreaker.call(client.get("/global"))
                .flatMap(r -> {
                    JsonNode data = reponse.data(r);
                    JsonNode v = data.has(cle) ? data.get(cle) : data.path("settings").path(cle);
                    return v.isMissingNode() || v.isNull() ? Mono.empty() : Mono.just(v.asString());
                });
    }

    @Override
    public Mono<String> genererNumero(String prefixe) {
        return circuitBreaker.call(client.post("/document-sequences", Map.of("prefix", prefixe,
                        "documentType", "HH_" + prefixe)))
                .flatMap(r -> Mono.justOrEmpty(reponse.texte(reponse.data(r), "number", "nextNumber", "value",
                        "reference")));
    }
}
