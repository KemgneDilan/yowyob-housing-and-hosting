package com.yowyob.hh.adapter.out.kernel.stub;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.publisher.Mono;
import com.yowyob.hh.adapter.common.KernelRequestContext;
import com.yowyob.hh.application.port.out.ActorClient;
import com.yowyob.hh.application.port.out.AdminClient;
import com.yowyob.hh.application.port.out.BusinessActorInfo;
import com.yowyob.hh.application.port.out.EmailService;
import com.yowyob.hh.application.port.out.FileClient;
import com.yowyob.hh.application.port.out.SettingsClient;
import com.yowyob.hh.application.port.out.SmsService;

/**
 * Kernel SIMULÉ, pour développer et faire une démonstration sans accès au Kernel (tenant et clé non
 * encore validés). Activé seulement par {@code hh.kernel.stub-enabled=true} ; jamais en production.
 * Chaque utilisateur reçoit un BusinessActor approuvé dérivé de son identifiant ; les fichiers ne
 * sont pas conservés ; les paramètres et séquences retombent sur les valeurs locales.
 */
@Configuration
@ConditionalOnProperty(name = "hh.kernel.stub-enabled", havingValue = "true")
public class StubKernelAdapters {

    private static final Logger LOGGER = LoggerFactory.getLogger(StubKernelAdapters.class);

    public StubKernelAdapters() {
        LOGGER.warn("Kernel SIMULÉ (hh.kernel.stub-enabled=true) : à n'utiliser qu'en développement.");
    }

    static UUID businessActorDe(UUID userId) {
        return UUID.nameUUIDFromBytes(("ba:" + userId).getBytes(StandardCharsets.UTF_8));
    }

    @Bean
    public ActorClient stubActorClient() {
        return new ActorClient() {
            @Override
            public Mono<BusinessActorInfo> getMyBusinessActor() {
                return Mono.deferContextual(ctx -> Mono.justOrEmpty(KernelRequestContext.lire(ctx)
                        .filter(k -> k.userId() != null)
                        .map(k -> new BusinessActorInfo(businessActorDe(k.userId()), "APPROVED", true))));
            }

            @Override
            public Mono<BusinessActorInfo> getBusinessActor(UUID businessActorId) {
                return getMyBusinessActor().filter(ba -> ba.id().equals(businessActorId));
            }

            @Override
            public Mono<BusinessActorInfo> creerBusinessActor(NouveauBusinessActor demande) {
                return getMyBusinessActor();
            }
        };
    }

    @Bean
    public FileClient stubFileClient() {
        return new FileClient() {
            @Override
            public Mono<String> uploadFichier(Fichier fichier) {
                return Mono.just("stub-" + UUID.randomUUID());
            }

            @Override
            public Mono<String> downloadFichier(String reference) {
                return Mono.just("https://example.invalid/fichiers/" + reference);
            }

            @Override
            public Mono<Void> rattacher(String reference, String cibleType, String cibleId) {
                return Mono.empty();
            }
        };
    }

    @Bean
    public AdminClient stubAdminClient() {
        return new AdminClient() {
            @Override
            public Mono<String> consulterAudit(Map<String, String> filtres) {
                return Mono.just("[]");
            }

            @Override
            public Mono<Void> approuverBA(UUID businessActorId) {
                return Mono.empty();
            }
        };
    }

    @Bean
    public SettingsClient stubSettingsClient() {
        return new SettingsClient() {
            @Override
            public Mono<String> getParametre(String cle) {
                return Mono.empty();
            }

            @Override
            public Mono<String> genererNumero(String prefixe) {
                return Mono.empty();
            }
        };
    }

    @Bean
    public StubNotificationRelay stubNotificationRelay() {
        return new StubNotificationRelay();
    }

    /** Journalise au lieu d'envoyer. */
    public static class StubNotificationRelay implements EmailService, SmsService {
        @Override
        public Mono<Void> envoyer(UUID destinataireId, String sujet, String corps) {
            return Mono.fromRunnable(() -> LOGGER.info("[e-mail simulé] {} : {}", destinataireId, corps));
        }

        @Override
        public Mono<Void> envoyer(UUID destinataireId, String corps) {
            return Mono.fromRunnable(() -> LOGGER.info("[SMS simulé] {} : {}", destinataireId, corps));
        }
    }
}
