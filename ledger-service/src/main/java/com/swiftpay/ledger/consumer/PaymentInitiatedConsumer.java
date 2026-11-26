package com.swiftpay.ledger.consumer;

import com.swiftpay.common.constants.KafkaTopics;
import com.swiftpay.common.enums.FraudStatus;
import com.swiftpay.common.event.FraudCheckResultEvent;
import com.swiftpay.ledger.service.LedgerService;

import lombok.RequiredArgsConstructor;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PaymentInitiatedConsumer {

    private final LedgerService ledgerService;

    @KafkaListener(
            topics = KafkaTopics.FRAUD_CHECK_RESULT,
            groupId = "ledger-group"
    )
    public void consume(
            FraudCheckResultEvent event) {
        if (event == null || event.getFraudStatus() == null) {
            throw new IllegalArgumentException(
                    "Fraud decision event and status are required"
            );
        }

        if (event.getFraudStatus() == FraudStatus.APPROVED) {
            ledgerService.processPayment(event);
            return;
        }

        ledgerService.rejectPayment(event, event.getReason());
    }
}