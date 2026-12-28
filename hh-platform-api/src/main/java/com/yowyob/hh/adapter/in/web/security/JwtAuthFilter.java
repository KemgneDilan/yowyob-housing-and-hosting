package com.yowyob.hh.adapter.in.web.security;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import com.yowyob.hh.adapter.common.KernelRequestContext;
import com.yowyob.hh.application.port.in.Acteur;

/**
 * Authentification : {@code Authorization: Bearer <JWT Kernel>} validé par {@link JwtRS256Validator}.
 * Sans en-tête, la requête continue anonyme (les routes publiques restent accessibles, les autres
 * sont refusées par l'autorisation). Jeton invalide ou d'un autre tenant : 401.
 * Pour la suite du traitement, le filtre place dans le contexte Reactor l'authentification Spring
 * Security et le {@link KernelRequestContext} (jeton + organisation) relayé au Kernel.
 */
public class JwtAuthFilter implements WebFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger(JwtAuthFilter.class);

    private final JwtRS256Validator validator;
    private final boolean enforceTenant;

    public JwtAuthFilter(JwtRS256Validator validator, boolean enforceTenant) {
        this.validator = validator;
        this.enforceTenant = enforceTenant;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String entete = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (entete == null || !entete.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return chain.filter(exchange);
        }
        String jeton = entete.substring(7).trim();
        return validator.valider(jeton)
                .map(jwt -> new Valide(jwt, JwtRS256Validator.acteur(jwt)))
                .onErrorResume(e -> {
                    LOGGER.debug("JWT refusé : {}", e.getMessage());
                    return Mono.empty();
                })
                .flatMap(v -> {
                    String tenant = exchange.getAttribute(TenantContextFilter.ATTRIBUT_TENANT);
                    String tid = v.jwt().getClaimAsString("tid");
                    if (enforceTenant && tid != null && tenant != null && !tid.equalsIgnoreCase(tenant)) {
                        return ReponsesErreur.ecrire(exchange, HttpStatus.UNAUTHORIZED,
                                "Jeton émis pour un autre tenant.").thenReturn(Boolean.TRUE);
                    }
                    KernelRequestContext kernel = new KernelRequestContext(jeton, v.acteur().userId(),
                            organisation(exchange, v.jwt()));
                    return chain.filter(exchange)
                            .contextWrite(ReactiveSecurityContextHolder.withAuthentication(
                                    new HhAuthentication(v.acteur(), jeton)))
                            .contextWrite(ctx -> KernelRequestContext.ecrire(ctx, kernel))
                            .thenReturn(Boolean.TRUE);
                })
                .switchIfEmpty(Mono.defer(() -> ReponsesErreur.ecrire(exchange, HttpStatus.UNAUTHORIZED,
                        "Jeton d'authentification invalide ou expiré.").thenReturn(Boolean.TRUE)))
                .then();
    }

    private record Valide(Jwt jwt, Acteur acteur) {
    }

    /** Organisation visée : en-tête X-Organization-Id, sinon claim {@code oid} du jeton. */
    private static UUID organisation(ServerWebExchange exchange, Jwt jwt) {
        String valeur = exchange.getRequest().getHeaders().getFirst("X-Organization-Id");
        if (valeur == null || valeur.isBlank()) {
            valeur = jwt.getClaimAsString("oid");
        }
        try {
            return valeur == null || valeur.isBlank() ? null : UUID.fromString(valeur.trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
