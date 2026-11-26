package com.swiftpay.fraud.integration;

import com.swiftpay.common.enums.CurrencyType;
import com.swiftpay.common.enums.FraudStatus;
import com.swiftpay.common.event.FraudCheckResultEvent;
import com.swiftpay.common.event.PaymentInitiatedEvent;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.springframework.kafka.support.serializer.JsonDeserializer;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Testcontainers
@EmbeddedKafka(
        partitions = 1,
        topics = {
                "payment-initiated",
                "fraud-check-result"
        },
        brokerProperties = {
                "auto.create.topics.enable=true"
        }
)
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FraudDetectionFlowIT {

    private static final String PAYMENT_INITIATED_TOPIC =
            "payment-initiated";

    private static final String FRAUD_RESULT_TOPIC =
            "fraud-check-result";

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>(
                    "postgres:16-alpine"
            )
                    .withDatabaseName("swiftpay")
                    .withUsername("swiftpay")
                    .withPassword("swiftpay");

    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>(
                    "redis:7-alpine"
            )
                    .withExposedPorts(6379);

    @Autowired
    private KafkaTemplate<String, Object> kafkaTemplate;

    @Autowired
    private EmbeddedKafkaBroker embeddedKafkaBroker;

    private Consumer<String, Object> resultConsumer;

    @DynamicPropertySource
    static void registerProperties(
            DynamicPropertyRegistry registry) {

        registry.add(
                "spring.datasource.url",
                POSTGRES::getJdbcUrl
        );

        registry.add(
                "spring.datasource.username",
                POSTGRES::getUsername
        );

        registry.add(
                "spring.datasource.password",
                POSTGRES::getPassword
        );

        registry.add(
                "spring.data.redis.host",
                REDIS::getHost
        );

        registry.add(
                "spring.data.redis.port",
                () -> REDIS
                        .getMappedPort(6379)
        );

        registry.add(
                "spring.flyway.enabled",
                () -> "false"
        );

        registry.add(
                "spring.jpa.hibernate.ddl-auto",
                () -> "create-drop"
        );
    }

    @BeforeAll
    void setUpConsumer() {

        Map<String, Object> consumerProperties =
                KafkaTestUtils.consumerProps(
                        "fraud-it-consumer",
                        "false",
                        embeddedKafkaBroker
                );

        consumerProperties.put(
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,
                "earliest"
        );

        JsonDeserializer<Object> deserializer =
                new JsonDeserializer<>();

        deserializer.addTrustedPackages(
                "com.swiftpay.common.event",
                "com.swiftpay.common.enums"
        );

        resultConsumer =
                new org.apache.kafka.clients.consumer.KafkaConsumer<>(
                        consumerProperties,
                        new StringDeserializer(),
                        deserializer
                );

        resultConsumer.subscribe(
                java.util.List.of(
                        FRAUD_RESULT_TOPIC
                )
        );
    }

    @AfterAll
    void tearDownConsumer() {

        if (resultConsumer != null) {
            resultConsumer.close();
        }
    }

    @Test
    void shouldProcessLowRiskPayment() {

        PaymentInitiatedEvent event = payment(
                "TXN-IT-001", 1001L, 2001L, "1000.00"
        );

        kafkaTemplate.send(
                PAYMENT_INITIATED_TOPIC,
                event.getTransactionId(),
                event
        );

        kafkaTemplate.flush();

        ConsumerRecord<String, Object> record =
                waitForFraudResult(
                        "TXN-IT-001"
                );

        assertNotNull(record);

        assertEquals(
                "TXN-IT-001",
                record.key()
        );

        FraudCheckResultEvent result =
                (FraudCheckResultEvent) record.value();

        assertEquals(
                "TXN-IT-001",
                result.getTransactionId()
        );

        assertEquals(15, result.getRiskScore());
        assertEquals(FraudStatus.APPROVED, result.getFraudStatus());
    }

    @Test
    void shouldBlockHighRiskPayment() {

        PaymentInitiatedEvent event = payment(
                "TXN-IT-002", 1002L, 2002L, "150000.00"
        );

        kafkaTemplate.send(
                PAYMENT_INITIATED_TOPIC,
                event.getTransactionId(),
                event
        );

        kafkaTemplate.flush();

        ConsumerRecord<String, Object> record =
                waitForFraudResult(
                        "TXN-IT-002"
                );

        assertNotNull(record);

        FraudCheckResultEvent result =
                (FraudCheckResultEvent) record.value();

        assertEquals(
                "TXN-IT-002",
                result.getTransactionId()
        );

        assertTrue(result.getRiskScore() >= 70);
        assertEquals(FraudStatus.BLOCKED, result.getFraudStatus());
    }

    private PaymentInitiatedEvent payment(
            String transactionId,
            Long senderId,
            Long receiverId,
            String amount) {
        PaymentInitiatedEvent event = new PaymentInitiatedEvent();
        event.setTransactionId(transactionId);
        event.setSenderId(senderId);
        event.setReceiverId(receiverId);
        event.setAmount(new BigDecimal(amount));
        event.setCurrency(CurrencyType.INR);
        return event;
    }

    private ConsumerRecord<String, Object> waitForFraudResult(
            String transactionId) {

        long timeout =
                System.currentTimeMillis() + 15000;

        while (System.currentTimeMillis() < timeout) {

            var records =
                    resultConsumer.poll(
                            Duration.ofMillis(500)
                    );

            for (ConsumerRecord<String, Object> record : records) {

                if (transactionId.equals(
                        record.key()
                )) {

                    return record;
                }
            }
        }

        fail(
                "Timed out waiting for fraud result. transactionId="
                        + transactionId
        );

        return null;
    }
}