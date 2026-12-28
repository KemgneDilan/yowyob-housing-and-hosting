package com.yowyob.hh.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Documentation OpenAPI. Derrière Traefik (préfixe /hh-platform-api retiré), SWAGGER_SERVER_URL
 * donne l'URL publique, sans quoi « Try it out » viserait la mauvaise adresse.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI hhOpenApi(@Value("${hh.swagger-server-url:}") String serverUrl) {
        OpenAPI api = new OpenAPI()
                .info(new Info().title("H&H Platform API")
                        .description("Maisons d'hôtes et chambres d'hôtes — consommateur du Kernel Yowyob. "
                                + "Authentification : JWT du Kernel (auth-core) en Bearer.")
                        .version("0.1.0"))
                .components(new Components().addSecuritySchemes("kernel-jwt", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("kernel-jwt"));
        if (serverUrl != null && !serverUrl.isBlank()) {
            api.servers(List.of(new Server().url(serverUrl)));
        }
        return api;
    }
}
