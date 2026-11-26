package com.swiftpay.fraud.consumer;

import com.swiftpay.common.constants.KafkaTopics;
import com.swiftpay.common.event.PaymentInitiatedEvent;
import com.swiftpay.fraud.service.FraudDetectionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentInitiatedConsumer {

    private final FraudDetectionService fraudDetectionService;

    @KafkaListener(
            topics = KafkaTopics.PAYMENT_INITIATED,
            groupId = "${spring.kafka.consumer.group-id}",
            containerFactory = "fraudKafkaListenerContainerFactory"
    )
    public void consume(PaymentInitiatedEvent event) {

        if (event == null) {
            throw new IllegalArgumentException(
                    "PaymentInitiatedEvent cannot be null"
            );
        }

        log.info(
                "Received PaymentInitiated event. transactionId={}, senderId={}, receiverId={}, amount={}",
                event.getTransactionId(),
                event.getSenderId(),
                event.getReceiverId(),
                event.getAmount()
        );

        fraudDetectionService.evaluateTransaction(event);

        log.info(
                "Fraud evaluation completed successfully. transactionId={}",
                event.getTransactionId()
        );
    }
}