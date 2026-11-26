package com.swiftpay.ledger.config;

import com.swiftpay.common.event.FraudCheckResultEvent;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;

import org.springframework.kafka.support.serializer.JsonDeserializer;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class KafkaConsumerConfig {

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, FraudCheckResultEvent>
    kafkaListenerContainerFactory() {

        Map<String, Object> config =
                new HashMap<>();

        config.put(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
                bootstrapServers
        );

        config.put(
                ConsumerConfig.GROUP_ID_CONFIG,
                "ledger-group"
        );

        @SuppressWarnings("deprecation")
        JsonDeserializer<FraudCheckResultEvent> deserializer =
                new JsonDeserializer<>(FraudCheckResultEvent.class);
        deserializer.addTrustedPackages(
                "com.swiftpay.common.event",
                "com.swiftpay.common.enums"
        );

        DefaultKafkaConsumerFactory<String, FraudCheckResultEvent>
                factory =
                new DefaultKafkaConsumerFactory<>(
                        config,
                        new StringDeserializer(),
                        deserializer
                );

        ConcurrentKafkaListenerContainerFactory<String, FraudCheckResultEvent>
                listenerFactory =
                new ConcurrentKafkaListenerContainerFactory<>();

        listenerFactory.setConsumerFactory(
                factory
        );

        return listenerFactory;
    }
}