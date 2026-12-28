package com.yowyob.hh.adapter.in.messaging;

import java.time.Duration;
import java.util.function.Function;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import reactor.core.Disposable;
import reactor.core.publisher.Mono;
import reactor.kafka.receiver.KafkaReceiver;
import reactor.kafka.receiver.ReceiverRecord;
import reactor.kafka.sender.KafkaSender;
import reactor.kafka.sender.SenderRecord;
import reactor.util.retry.Retry;
import com.yowyob.hh.adapter.out.messaging.EvenementCodec;
import com.yowyob.hh.domain.event.EvenementDomaine;

/**
 * Boucle de consommation commune (Reactor Kafka, KafkaReceiver) : chaque message est traité dans
 * l'ordre, réessayé 3 fois (attente croissante), puis envoyé dans la DLQ s'il échoue encore ;
 * l'offset n'est acquitté qu'après traitement ou mise en DLQ. Kafka absent : reconnexion avec
 * attente croissante, sans arrêter l'application.
 */
final class ConsommateurKafka {

    private ConsommateurKafka() {
    }

    static Disposable demarrer(String nom, KafkaReceiver<String, String> receiver, KafkaSender<String, String> sender,
            String dlq, EvenementCodec codec, Function<EvenementDomaine, Mono<Void>> traitement, Logger logger) {
        return receiver.receive()
                .concatMap(record -> traiter(nom, record, sender, dlq, codec, traitement, logger)
                        .doFinally(s -> record.receiverOffset().acknowledge()))
                .retryWhen(Retry.backoff(Long.MAX_VALUE, Duration.ofSeconds(2)).maxBackoff(Duration.ofMinutes(1))
                        .doBeforeRetry(s -> logger.warn("Consommateur {} : reconnexion à Kafka ({})", nom,
                                s.failure().toString())))
                .subscribe();
    }

    private static Mono<Void> traiter(String nom, ReceiverRecord<String, String> record,
            KafkaSender<String, String> sender, String dlq, EvenementCodec codec,
            Function<EvenementDomaine, Mono<Void>> traitement, Logger logger) {
        return Mono.fromCallable(() -> codec.lire(record.value()))
                .flatMap(evt -> traitement.apply(evt)
                        .retryWhen(Retry.backoff(3, Duration.ofMillis(500))))
                .onErrorResume(e -> {
                    logger.error("Consommateur {} : message {}@{} envoyé en DLQ après échecs ({})", nom,
                            record.topic(), record.offset(), e.toString());
                    ProducerRecord<String, String> pr = new ProducerRecord<>(dlq, record.key(), record.value());
                    pr.headers().add("hh-source-topic", record.topic().getBytes())
                            .add("hh-consumer", nom.getBytes())
                            .add("hh-error", String.valueOf(e.getMessage()).getBytes());
                    return sender.send(Mono.just(SenderRecord.create(pr, null))).then()
                            .onErrorResume(x -> {
                                logger.error("DLQ injoignable, message {}@{} perdu", record.topic(), record.offset());
                                return Mono.empty();
                            });
                });
    }
}
