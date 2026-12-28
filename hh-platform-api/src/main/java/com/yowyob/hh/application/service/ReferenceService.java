package com.yowyob.hh.application.service;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.out.SettingsClient;

/**
 * Références lisibles (RES-…, ANN-…, HEB-…, BLQ-…) : séquence de settings-core en priorité ; repli
 * local unique (date + 6 caractères aléatoires) si le Kernel ne répond pas, pour ne pas bloquer.
 */
@Component
public class ReferenceService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ReferenceService.class);
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SettingsClient settings;

    public ReferenceService(SettingsClient settings) {
        this.settings = settings;
    }

    public Mono<String> generer(String prefixe) {
        return settings.genererNumero(prefixe)
                .filter(n -> !n.isBlank())
                .onErrorResume(e -> {
                    LOGGER.debug("Séquence {} indisponible dans settings-core ({}) : référence locale", prefixe,
                            e.toString());
                    return Mono.empty();
                })
                .switchIfEmpty(Mono.fromSupplier(() -> locale(prefixe)));
    }

    static String locale(String prefixe) {
        StringBuilder sb = new StringBuilder(prefixe).append('-')
                .append(LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)).append('-');
        for (int i = 0; i < 6; i++) {
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
