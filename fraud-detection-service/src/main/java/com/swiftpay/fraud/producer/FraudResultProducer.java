package com.swiftpay.fraud.producer;

import com.swiftpay.common.constants.KafkaTopics;
import com.swiftpay.common.event.FraudCheckResultEvent;
import com.swiftpay.fraud.exception.FraudProcessingException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
@RequiredArgsConstructor
@Slf4j
public class FraudResultProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public void publish(FraudCheckResultEvent event) {
        String transactionId = event.getTransactionId();
        try {
            var result = kafkaTemplate.send(
                    KafkaTopics.FRAUD_CHECK_RESULT,
                    transactionId,
                    event
            ).get(30, TimeUnit.SECONDS);
            log.debug(
                    "Fraud decision published. transactionId={}, topic={}, partition={}, offset={}",
                    transactionId,
                    result.getRecordMetadata().topic(),
                    result.getRecordMetadata().partition(),
                    result.getRecordMetadata().offset()
            );
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new FraudProcessingException(
                    "Interrupted while publishing fraud decision for " + transactionId,
                    exception
            );
        } catch (ExecutionException | TimeoutException exception) {
            throw new FraudProcessingException(
                    "Failed to publish fraud decision for " + transactionId,
                    exception
            );
        }
    }
}