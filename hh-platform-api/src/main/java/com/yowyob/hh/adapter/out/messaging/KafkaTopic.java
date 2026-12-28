package com.yowyob.hh.adapter.out.messaging;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.errors.TopicExistsException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import com.yowyob.hh.config.HhProperties;
import com.yowyob.hh.domain.event.TypeEvenement;

/**
 * Sujets Kafka d'H&H : reservation, annonce, hebergement, notification, et la file des messages en
 * échec (DLQ). Créés au démarrage s'ils manquent (3 partitions, réplication par défaut du broker),
 * sans bloquer le démarrage : Kafka absent = avertissement, l'API sert quand même.
 */
@Component
public class KafkaTopic {

    private static final Logger LOGGER = LoggerFactory.getLogger(KafkaTopic.class);

    private final HhProperties.Kafka kafka;
    private final String bootstrapServers;

    public KafkaTopic(HhProperties properties,
            @Value("${spring.kafka.bootstrap-servers:localhost:9092}") String bootstrapServers) {
        this.kafka = properties.kafka();
        this.bootstrapServers = bootstrapServers;
    }

    public String reservationEvents() {
        return kafka.reservationTopic();
    }

    public String dlqEvents() {
        return kafka.dlqTopic();
    }

    public String pour(TypeEvenement.Famille famille) {
        return switch (famille) {
            case RESERVATION -> kafka.reservationTopic();
            case ANNONCE -> kafka.annonceTopic();
            case HEBERGEMENT -> kafka.hebergementTopic();
            case NOTIFICATION -> kafka.notificationTopic();
        };
    }

    @EventListener(ApplicationReadyEvent.class)
    public void creerSujets() {
        List<NewTopic> sujets = List.of(kafka.reservationTopic(), kafka.annonceTopic(), kafka.hebergementTopic(),
                        kafka.notificationTopic(), kafka.dlqTopic()).stream()
                .map(nom -> new NewTopic(nom, Optional.of(3), Optional.empty()))
                .toList();
        Mono.using(() -> AdminClient.create(Map.<String, Object>of(
                                AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
                                AdminClientConfig.DEFAULT_API_TIMEOUT_MS_CONFIG, 10_000,
                                AdminClientConfig.REQUEST_TIMEOUT_MS_CONFIG, 5_000)),
                        admin -> Flux.fromIterable(admin.createTopics(sujets).values().entrySet())
                                .flatMap(e -> Mono.fromCompletionStage(e.getValue().toCompletionStage())
                                        .doOnSuccess(x -> LOGGER.info("Sujet Kafka créé : {}", e.getKey()))
                                        .onErrorResume(err -> {
                                            Throwable cause = err.getCause() == null ? err : err.getCause();
                                            if (!(cause instanceof TopicExistsException)) {
                                                LOGGER.warn("Sujet Kafka {} non créé : {}", e.getKey(), cause.getMessage());
                                            }
                                            return Mono.empty();
                                        }))
                                .then(),
                        AdminClient::close)
                .subscribeOn(Schedulers.boundedElastic())
                .subscribe(x -> { }, err -> LOGGER.warn("Kafka injoignable au démarrage ({}) : sujets non vérifiés",
                        err.getMessage()));
    }
}
