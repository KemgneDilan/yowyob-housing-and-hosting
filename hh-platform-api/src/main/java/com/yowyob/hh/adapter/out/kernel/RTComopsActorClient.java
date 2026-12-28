package com.yowyob.hh.adapter.out.kernel;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import com.yowyob.hh.adapter.in.web.KernelApiException;
import com.yowyob.hh.application.port.out.ActorClient;
import com.yowyob.hh.application.port.out.BusinessActorInfo;

/**
 * Adaptateur actor-core, bâti sur le client généré {@link ActorKernelClient} (non modifié).
 * Contrat observé dans les projets Yowyob : {@code GET /api/actors/me} renvoie le profil
 * BusinessActor (id, governanceStatus, isActive) ou 404 s'il n'existe pas encore ;
 * {@code POST /api/actors/onboarding} le crée.
 */
@Component
@ConditionalOnProperty(name = "hh.kernel.stub-enabled", havingValue = "false", matchIfMissing = true)
public class RTComopsActorClient implements ActorClient {

    private final ActorKernelClient client;
    private final KernelCircuitBreaker circuitBreaker;
    private final KernelReponse reponse;

    public RTComopsActorClient(ActorKernelClient client, KernelCircuitBreaker circuitBreaker, KernelReponse reponse) {
        this.client = client;
        this.circuitBreaker = circuitBreaker;
        this.reponse = reponse;
    }

    @Override
    public Mono<BusinessActorInfo> getMyBusinessActor() {
        return circuitBreaker.call(client.get("/me")
                        .onErrorResume(e -> e instanceof KernelApiException k && k.status() == 404, e -> Mono.empty()))
                .flatMap(corps -> Mono.justOrEmpty(info(reponse.data(corps))));
    }

    @Override
    public Mono<BusinessActorInfo> getBusinessActor(UUID businessActorId) {
        return getMyBusinessActor().filter(ba -> ba.id().equals(businessActorId));
    }

    @Override
    public Mono<BusinessActorInfo> creerBusinessActor(NouveauBusinessActor demande) {
        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("name", demande.nom());
        corps.put("businessId", demande.businessId());
        corps.put("role", "OWNER");
        corps.put("type", "BUSINESS");
        corps.put("isIndividual", true);
        corps.put("isActive", true);
        return circuitBreaker.call(client.post("/onboarding", corps))
                .flatMap(r -> Mono.justOrEmpty(info(reponse.data(r))));
    }

    private BusinessActorInfo info(JsonNode data) {
        String id = reponse.texte(data, "id", "businessActorId");
        if (id == null) {
            return null;
        }
        JsonNode actif = data.has("isActive") ? data.get("isActive") : data.path("active");
        return new BusinessActorInfo(UUID.fromString(id), reponse.texte(data, "governanceStatus", "status"),
                actif.isMissingNode() || actif.isNull() || actif.asBoolean(true));
    }
}
