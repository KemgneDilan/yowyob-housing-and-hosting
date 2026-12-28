package com.yowyob.hh.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.codec.ServerCodecConfigurer;
import org.springframework.http.codec.multipart.DefaultPartHttpMessageReader;
import org.springframework.http.codec.multipart.MultipartHttpMessageReader;
import org.springframework.web.reactive.config.WebFluxConfigurer;

/**
 * Multipart en flux de {@code DataBuffer} : chaque partie est lue au fil de l'eau (rien n'est
 * chargé entièrement en mémoire au-delà de 256 Ko, le reste passe sur disque temporaire), avec un
 * plafond de 5 Mo par photo et un nombre de parties borné.
 */
@Configuration
public class WebFluxConfig implements WebFluxConfigurer {

    private final HhProperties properties;

    public WebFluxConfig(HhProperties properties) {
        this.properties = properties;
    }

    @Override
    public void configureHttpMessageCodecs(ServerCodecConfigurer configurer) {
        DefaultPartHttpMessageReader partReader = new DefaultPartHttpMessageReader();
        partReader.setMaxInMemorySize(256 * 1024);
        partReader.setMaxDiskUsagePerPart(properties.photos().maxOctets());
        partReader.setMaxParts(properties.photos().maxParEnvoi() + 4);
        configurer.defaultCodecs().multipartReader(new MultipartHttpMessageReader(partReader));
    }
}
