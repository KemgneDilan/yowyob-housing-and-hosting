package com.yowyob.hh.adapter.in.messaging;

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
import com.yowyob.hh.application.port.in.TraiterEvenementUseCase;
import com.yowyob.hh.config.HhProperties;
import com.yowyob.hh.domain.event.EvenementDomaine;

/** UC7 — écoute réservations, annonces et hébergements, et crée les notifications (idempotent). */
@Component
@ConditionalOnProperty(name = "hh.kafka.consumers-enabled", havingValue = "true", matchIfMissing = true)
public class NotificationConsumer {

    private static final Logger LOGGER = LoggerFactory.getLogger(NotificationConsumer.class);

    private final KafkaReceiver<String, String> receiver;
    private final KafkaSender<String, String> sender;
    private final EvenementCodec codec;
    private final TraiterEvenementUseCase traiter;
    private final String dlq;
    private Disposable abonnement;

    public NotificationConsumer(@Qualifier("notificationReceiver") KafkaReceiver<String, String> receiver,
            KafkaSender<String, String> sender, EvenementCodec codec, TraiterEvenementUseCase traiter,
            HhProperties properties) {
        this.receiver = receiver;
        this.sender = sender;
        this.codec = codec;
        this.traiter = traiter;
        this.dlq = properties.kafka().dlqTopic();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void demarrer() {
        abonnement = ConsommateurKafka.demarrer("notification", receiver, sender, dlq, codec, this::consume, LOGGER);
    }

    public Mono<Void> consume(EvenementDomaine e) {
        return traiter.traiter(e);
    }

    @PreDestroy
    public void arreter() {
        if (abonnement != null) {
            abonnement.dispose();
        }
    }
}
