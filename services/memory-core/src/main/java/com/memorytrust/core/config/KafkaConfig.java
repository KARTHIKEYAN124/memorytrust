package com.memorytrust.core.config;

import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.ConcurrentMessageListenerContainer;
import org.springframework.kafka.config.KafkaListenerContainerFactory;
import org.springframework.kafka.support.serializer.JsonSerializer;

import java.util.HashMap;
import java.util.Map;

@Configuration
@EnableKafka
public class KafkaConfig {

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Bean
    @ConditionalOnMissingBean(KafkaAdmin.class)
    public KafkaAdmin kafkaAdmin() {
        Map<String, Object> configs = new HashMap<>();
        configs.put(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        return new KafkaAdmin(configs);
    }

    @Bean
    public NewTopic memoryIngestionTopic() {
        return TopicBuilder.name("memory-ingestion-events")
            .partitions(3)
            .replicas(1)
            .config("retention.ms", String.valueOf(7 * 24 * 60 * 60 * 1000)) // 7 days
            .config("compression.type", "snappy")
            .build();
    }

    @Bean
    public NewTopic memoryRetrievalTopic() {
        return TopicBuilder.name("memory-retrieval-events")
            .partitions(3)
            .replicas(1)
            .config("retention.ms", String.valueOf(3 * 24 * 60 * 60 * 1000)) // 3 days
            .config("compression.type", "snappy")
            .build();
    }

    @Bean
    public NewTopic securityIncidentTopic() {
        return TopicBuilder.name("security-incident-events")
            .partitions(3)
            .replicas(1)
            .config("retention.ms", String.valueOf(30 * 24 * 60 * 60 * 1000)) // 30 days
            .config("compression.type", "snappy")
            .build();
    }

    @Bean
    public NewTopic provenanceTopic() {
        return TopicBuilder.name("provenance-events")
            .partitions(3)
            .replicas(1)
            .config("retention.ms", String.valueOf(365 * 24 * 60 * 60 * 1000)) // 1 year
            .config("compression.type", "snappy")
            .build();
    }

    @Bean
    public ProducerFactory<String, Object> producerFactory() {
        Map<String, Object> configProps = new HashMap<>();
        configProps.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        configProps.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        configProps.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class);
        configProps.put(ProducerConfig.ACKS_CONFIG, "all");
        configProps.put(ProducerConfig.RETRIES_CONFIG, 3);
        configProps.put(ProducerConfig.LINGER_MS_CONFIG, 10);
        configProps.put(ProducerConfig.BATCH_SIZE_CONFIG, 16384);
        configProps.put(ProducerConfig.COMPRESSION_TYPE_CONFIG, "snappy");
        configProps.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, 5);
        configProps.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);

        return new DefaultKafkaProducerFactory<>(configProps);
    }

    @Bean
    public KafkaListenerContainerFactory<ConcurrentMessageListenerContainer<String, Object>> kafkaListenerContainerFactory() {
        var factory = new org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory<String, Object>();
        factory.setConcurrency(3);
        factory.getContainerProperties().setAckMode(org.springframework.kafka.listener.ContainerProperties.AckMode.BATCH);
        return factory;
    }
}
