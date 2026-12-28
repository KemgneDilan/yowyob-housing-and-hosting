package com.yowyob.hh.adapter.out.messaging;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.kafka.sender.KafkaSender;
import reactor.kafka.sender.SenderRecord;
import com.yowyob.hh.application.port.out.EventPublisher;
import com.yowyob.hh.domain.event.EvenementDomaine;

/**
 * Publication Kafka (Reactor Kafka). Appelée APRÈS la validation de la transaction ; l'envoi est
 * détaché de la requête : la réponse HTTP n'attend pas l'accusé de Kafka, et une panne de Kafka est
 * journalisée sans faire échouer l'opération déjà validée. Clé = hébergement ou annonce (ordre
 * garanti par agrégat). Limite connue : sans outbox transactionnelle, un événement peut être perdu
 * si Kafka est indisponible au moment de l'envoi (voir docs/DECISIONS.md).
 */
@Component
public class KafkaEventPublisher implements EventPublisher {

    private static final Logger LOGGER = LoggerFactory.getLogger(KafkaEventPublisher.class);

    private final KafkaSender<String, String> sender;
    private final KafkaTopic topics;
    private final EvenementCodec codec;

    public KafkaEventPublisher(KafkaSender<String, String> sender, KafkaTopic topics, EvenementCodec codec) {
        this.sender = sender;
        this.topics = topics;
        this.codec = codec;
    }

    @Override
    public Mono<Void> publish(EvenementDomaine evenement) {
        return Mono.fromRunnable(() -> envoyer(evenement));
    }

    private void envoyer(EvenementDomaine e) {
        String sujet = topics.pour(e.type().famille());
        SenderRecord<String, String, String> record = SenderRecord.create(
                new ProducerRecord<>(sujet, e.cle(), codec.ecrire(e)), e.eventId().toString());
        sender.send(Mono.just(record))
                .doOnNext(r -> {
                    if (r.exception() != null) {
                        LOGGER.warn("Événement {} {} non publié : {}", e.type(), e.eventId(), r.exception().toString());
                    }
                })
                .subscribe(r -> { }, err -> LOGGER.warn("Événement {} {} non publié : {}", e.type(), e.eventId(),
                        err.toString()));
    }
}
