package com.yowyob.hh.adapter.in.messaging;

import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import jakarta.annotation.PreDestroy;
import reactor.core.Disposable;
import reactor.core.publisher.Mono;
import reactor.kafka.receiver.KafkaReceiver;
import reactor.kafka.sender.KafkaSender;
import com.yowyob.hh.adapter.out.messaging.EvenementCodec;
import com.yowyob.hh.application.port.in.MaintenanceAutoUseCase;
import com.yowyob.hh.config.HhProperties;
import com.yowyob.hh.domain.event.EvenementDomaine;
import com.yowyob.hh.domain.event.TypeEvenement;

/** UC14b — écoute les séjours terminés et pose la nuit de maintenance (idempotent côté service). */
@Component
@ConditionalOnProperty(name = "hh.kafka.consumers-enabled", havingValue = "true", matchIfMissing = true)
public class MaintenanceConsumer {

    private static final Logger LOGGER = LoggerFactory.getLogger(MaintenanceConsumer.class);

    private final KafkaReceiver<String, String> receiver;
    private final KafkaSender<String, String> sender;
    private final EvenementCodec codec;
    private final MaintenanceAutoUseCase maintenance;
    private final String dlq;
    private Disposable abonnement;

    public MaintenanceConsumer(@Qualifier("maintenanceReceiver") KafkaReceiver<String, String> receiver,
            KafkaSender<String, String> sender, EvenementCodec codec, MaintenanceAutoUseCase maintenance,
            HhProperties properties) {
        this.receiver = receiver;
        this.sender = sender;
        this.codec = codec;
        this.maintenance = maintenance;
        this.dlq = properties.kafka().dlqTopic();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void demarrer() {
        abonnement = ConsommateurKafka.demarrer("maintenance", receiver, sender, dlq, codec, this::consume, LOGGER);
    }

    public Mono<Void> consume(EvenementDomaine e) {
        if (e.type() != TypeEvenement.ReservationTerminee) {
            return Mono.empty();
        }
        return maintenance.creerBlocageAuto(e.uuid("hebergementId"), LocalDate.parse(e.texte("depart"))).then();
    }

    @PreDestroy
    public void arreter() {
        if (abonnement != null) {
            abonnement.dispose();
        }
    }
}
