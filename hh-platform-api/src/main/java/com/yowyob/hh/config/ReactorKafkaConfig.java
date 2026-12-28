package com.yowyob.hh.config;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.kafka.receiver.KafkaReceiver;
import reactor.kafka.receiver.ReceiverOptions;
import reactor.kafka.sender.KafkaSender;
import reactor.kafka.sender.SenderOptions;

/**
 * Kafka réactif (Reactor Kafka) : un émetteur partagé et un récepteur par consommateur, chacun avec
 * son groupe. Aucune connexion n'est ouverte à la création des beans : le récepteur ne se connecte
 * qu'à l'abonnement, ce qui laisse l'API démarrer même si Kafka est indisponible.
 */
@Configuration
public class ReactorKafkaConfig {

    private final String bootstrapServers;
    private final HhProperties.Kafka kafka;

    public ReactorKafkaConfig(@Value("${spring.kafka.bootstrap-servers:localhost:9092}") String bootstrapServers,
            HhProperties properties) {
        this.bootstrapServers = bootstrapServers;
        this.kafka = properties.kafka();
    }

    @Bean(destroyMethod = "close")
    public KafkaSender<String, String> kafkaSender() {
        Map<String, Object> props = new HashMap<>();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.ACKS_CONFIG, "all");
        props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        // Un Kafka absent ne doit pas bloquer une requête : on abandonne vite (l'événement est journalisé).
        props.put(ProducerConfig.MAX_BLOCK_MS_CONFIG, 3_000);
        props.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, 5_000);
        props.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 10_000);
        return KafkaSender.create(SenderOptions.<String, String>create(props));
    }

    /** UC14b : maintenance automatique après séjour. */
    @Bean
    public KafkaReceiver<String, String> maintenanceReceiver() {
        return KafkaReceiver.create(receiverOptions(kafka.maintenanceGroupId(), List.of(kafka.reservationTopic())));
    }

    /** UC7 : notifications in-app (+ e-mail / SMS via le Kernel). */
    @Bean
    public KafkaReceiver<String, String> notificationReceiver() {
        return KafkaReceiver.create(receiverOptions(kafka.notificationGroupId(), kafka.notificationSources()));
    }

    private ReceiverOptions<String, String> receiverOptions(String groupId, List<String> topics) {
        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        return ReceiverOptions.<String, String>create(props).subscription(topics);
    }
}
