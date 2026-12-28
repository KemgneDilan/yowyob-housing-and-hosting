package com.yowyob.hh.application.service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.out.Cache;
import com.yowyob.hh.application.port.out.SettingsClient;
import com.yowyob.hh.config.HhProperties;

/**
 * Paramètres de la plateforme : la valeur de settings-core prime (réglable sans redéploiement), le
 * fichier de configuration sert de repli. Lecture mise en cache 10 minutes ; une panne du Kernel ne
 * bloque jamais une réservation (on retombe sur la valeur locale).
 */
@Component
public class ReglesPlateforme {

    static final String DELAI_REPONSE_HEURES = "hh.reservation.delai-reponse-heures";
    static final String MAX_NUITS = "hh.reservation.max-nuits";
    private static final Logger LOGGER = LoggerFactory.getLogger(ReglesPlateforme.class);
    private static final Duration TTL = Duration.ofMinutes(10);

    private final SettingsClient settings;
    private final Cache cache;
    private final HhProperties.Reservation defaut;
    private final ZoneId zone;

    public ReglesPlateforme(SettingsClient settings, Cache cache, HhProperties properties) {
        this.settings = settings;
        this.cache = cache;
        this.defaut = properties.reservation();
        this.zone = ZoneId.of(defaut.fuseauHoraire());
    }

    /** RG-06 : délai de réponse du prestataire (24 h par défaut). */
    public Mono<Duration> delaiReponse() {
        return entier(DELAI_REPONSE_HEURES).map(h -> Duration.ofHours(h)).defaultIfEmpty(defaut.delaiReponse());
    }

    /** RG-05 : nombre maximal de nuits (30 par défaut). */
    public Mono<Integer> maxNuits() {
        return entier(MAX_NUITS).defaultIfEmpty(defaut.maxNuits());
    }

    /** « Aujourd'hui » au Cameroun : les dates de séjour s'entendent en heure de Douala. */
    public LocalDate aujourdhui() {
        return LocalDate.now(zone);
    }

    public ZoneId zone() {
        return zone;
    }

    private Mono<Integer> entier(String cle) {
        String cacheKey = "settings:" + cle;
        return cache.getRaw(cacheKey)
                .switchIfEmpty(Mono.defer(() -> settings.getParametre(cle)
                        .flatMap(v -> cache.setRaw(cacheKey, v, TTL).thenReturn(v))))
                .flatMap(v -> {
                    try {
                        int n = Integer.parseInt(v.trim());
                        return n > 0 ? Mono.just(n) : Mono.<Integer>empty();
                    } catch (NumberFormatException e) {
                        LOGGER.warn("Paramètre {} invalide dans settings-core : « {} »", cle, v);
                        return Mono.<Integer>empty();
                    }
                })
                .onErrorResume(e -> {
                    LOGGER.debug("Paramètre {} indisponible ({}), valeur locale utilisée", cle, e.toString());
                    return Mono.empty();
                });
    }
}
