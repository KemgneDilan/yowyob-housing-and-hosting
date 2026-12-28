package com.yowyob.hh.adapter.out.kernel;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import com.yowyob.hh.adapter.common.KernelRequestContext;
import com.yowyob.hh.application.port.out.EmailService;
import com.yowyob.hh.application.port.out.SmsService;
import com.yowyob.hh.config.HhProperties;

/**
 * E-mail et SMS : H&H ne parle à aucun fournisseur, il délègue à notification-core
 * ({@code POST /api/notifications/deliveries}) au nom de l'organisation « H&H Platform »
 * (X-Organization-Id), via le client généré {@link NotificationKernelClient}.
 */
@Component
@ConditionalOnProperty(name = "hh.kernel.stub-enabled", havingValue = "false", matchIfMissing = true)
public class KernelNotificationRelay implements EmailService, SmsService {

    private final NotificationKernelClient client;
    private final KernelCircuitBreaker circuitBreaker;
    private final UUID organisation;

    public KernelNotificationRelay(NotificationKernelClient client, KernelCircuitBreaker circuitBreaker,
            HhProperties properties) {
        this.client = client;
        this.circuitBreaker = circuitBreaker;
        String org = properties.kernel().plateformeOrganizationId();
        this.organisation = org == null || org.isBlank() ? null : UUID.fromString(org);
    }

    @Override
    public Mono<Void> envoyer(UUID destinataireId, String sujet, String corps) {
        return livrer("EMAIL", destinataireId, sujet, corps);
    }

    @Override
    public Mono<Void> envoyer(UUID destinataireId, String corps) {
        return livrer("SMS", destinataireId, null, corps);
    }

    private Mono<Void> livrer(String canal, UUID destinataire, String sujet, String corps) {
        Map<String, Object> livraison = new LinkedHashMap<>();
        livraison.put("channel", canal);
        livraison.put("recipientId", destinataire.toString());
        if (sujet != null) {
            livraison.put("subject", sujet);
        }
        livraison.put("body", corps);
        livraison.put("variables", Map.of("message", corps));
        return circuitBreaker.call(client.post("/deliveries", livraison)
                        .contextWrite(ctx -> organisation == null ? ctx
                                : KernelRequestContext.ecrire(ctx, KernelRequestContext.organisation(organisation))))
                .then();
    }
}
