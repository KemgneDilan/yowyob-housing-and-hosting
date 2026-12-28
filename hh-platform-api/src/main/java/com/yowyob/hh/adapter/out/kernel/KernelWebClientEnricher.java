package com.yowyob.hh.adapter.out.kernel;

import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import com.yowyob.hh.adapter.common.KernelRequestContext;

/**
 * Complète le WebClient généré par devstarter (KernelWebClientConfiguration) SANS modifier les
 * fichiers générés : les 14 clients Kernel envoient désormais, en plus de X-Client-Id / X-Api-Key /
 * X-Tenant-Id, le jeton de l'utilisateur ({@code Authorization: Bearer}) et l'organisation
 * ({@code X-Organization-Id}) lus dans le contexte Reactor de la requête en cours.
 */
@Component
public class KernelWebClientEnricher implements BeanPostProcessor {

    static final String BEAN = "kernelWebClient";

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        if (BEAN.equals(beanName) && bean instanceof WebClient client) {
            return client.mutate().filter(contexte()).build();
        }
        return bean;
    }

    static ExchangeFilterFunction contexte() {
        return (request, next) -> Mono.deferContextual(ctx -> {
            ClientRequest.Builder builder = ClientRequest.from(request);
            KernelRequestContext.lire(ctx).ifPresent(k -> builder.headers(h -> {
                if (k.bearerToken() != null && !h.containsHeader(HttpHeaders.AUTHORIZATION)) {
                    h.setBearerAuth(k.bearerToken());
                }
                if (k.organizationId() != null && !h.containsHeader("X-Organization-Id")) {
                    h.set("X-Organization-Id", k.organizationId().toString());
                }
            }));
            return next.exchange(builder.build());
        });
    }
}
