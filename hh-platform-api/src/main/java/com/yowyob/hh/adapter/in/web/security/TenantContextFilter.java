package com.yowyob.hh.adapter.in.web.security;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Premier filtre : H&H est une ClientApplication d'UN tenant du Kernel (KERNEL_TENANT_ID). Un
 * en-tête X-Tenant-Id facultatif doit le désigner ; sinon la requête est refusée (400). Le tenant
 * est ensuite exposé aux filtres suivants (le JWT doit porter le même, claim {@code tid}).
 */
public class TenantContextFilter implements WebFilter {

    public static final String ATTRIBUT_TENANT = "hh.tenantId";
    private final String tenantId;

    public TenantContextFilter(String tenantId) {
        this.tenantId = tenantId;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String demande = exchange.getRequest().getHeaders().getFirst("X-Tenant-Id");
        if (demande != null && !demande.isBlank() && !demande.trim().equalsIgnoreCase(tenantId)) {
            return ReponsesErreur.ecrire(exchange, HttpStatus.BAD_REQUEST, "Tenant inconnu pour cette application.");
        }
        exchange.getAttributes().put(ATTRIBUT_TENANT, tenantId);
        return chain.filter(exchange);
    }
}
