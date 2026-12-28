package com.yowyob.hh.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableReactiveMethodSecurity;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import com.yowyob.hh.adapter.in.web.security.JwtAuthFilter;
import com.yowyob.hh.adapter.in.web.security.JwtRS256Validator;
import com.yowyob.hh.adapter.in.web.security.ReponsesErreur;
import com.yowyob.hh.adapter.in.web.security.TenantContextFilter;

/**
 * Chaîne de sécurité : TenantContextFilter → JwtAuthFilter → autorisation. API sans état (aucune
 * session, pas de CSRF : authentification par jeton porteur, jamais par cookie). Routes publiques :
 * recherche, fiche d'annonce, calendrier, santé, documentation ; tout le reste exige un jeton.
 * Les droits d'administration sont vérifiés par @PreAuthorize sur les contrôleurs admin.
 */
@Configuration
@EnableWebFluxSecurity
@EnableReactiveMethodSecurity
public class SecurityConfig {

    @Bean
    public JwtRS256Validator jwtRS256Validator(HhProperties properties) {
        return new JwtRS256Validator(properties.security());
    }

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http, JwtRS256Validator validator,
            HhProperties properties, KernelClientProperties kernel) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .logout(ServerHttpSecurity.LogoutSpec::disable)
                .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                .addFilterAt(new TenantContextFilter(kernel.tenantId()), SecurityWebFiltersOrder.FIRST)
                .addFilterAt(new JwtAuthFilter(validator, properties.security().enforceTenant()),
                        SecurityWebFiltersOrder.AUTHENTICATION)
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((exchange, ex) -> ReponsesErreur.ecrire(exchange, HttpStatus.UNAUTHORIZED,
                                "Authentification requise."))
                        .accessDeniedHandler((exchange, ex) -> ReponsesErreur.ecrire(exchange, HttpStatus.FORBIDDEN,
                                "Accès refusé.")))
                .authorizeExchange(a -> a
                        .pathMatchers("/actuator/health/**", "/actuator/info", "/v3/api-docs/**", "/swagger-ui.html",
                                "/swagger-ui/**", "/webjars/**").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/annonces/mes-annonces").authenticated()
                        .pathMatchers(HttpMethod.GET, "/api/search", "/api/annonces/{id}",
                                "/api/hebergements/{id}/calendrier").permitAll()
                        .anyExchange().authenticated())
                .build();
    }
}
