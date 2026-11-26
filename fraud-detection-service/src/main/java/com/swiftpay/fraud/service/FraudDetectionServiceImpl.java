package com.swiftpay.fraud.service;

import com.swiftpay.common.event.FraudCheckResultEvent;
import com.swiftpay.common.event.PaymentInitiatedEvent;
import com.swiftpay.fraud.entity.FraudTransaction;
import com.swiftpay.fraud.producer.FraudResultProducer;
import com.swiftpay.fraud.repository.FraudTransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class FraudDetectionServiceImpl
        implements FraudDetectionService {

    private final FraudDecisionAgent fraudDecisionAgent;
    private final FraudResultProducer fraudResultProducer;
    private final FraudTransactionRepository fraudTransactionRepository;

    @Override
    public void evaluateTransaction(PaymentInitiatedEvent event) {

        validateEvent(event);

        String transactionId = event.getTransactionId();

        Optional<FraudTransaction> previousDecision =
                fraudTransactionRepository.findByTransactionId(transactionId);
        if (previousDecision.isPresent()) {
            fraudResultProducer.publish(previousDecisionEvent(event, previousDecision.get()));
            return;
        }

        FraudDecisionAgent.FraudDecision decision =
                fraudDecisionAgent.evaluate(event);
        FraudTransaction transaction = FraudTransaction.builder()
                .transactionId(transactionId)
                .senderId(event.getSenderId().toString())
                .receiverId(event.getReceiverId().toString())
                .amount(event.getAmount())
                .currency(event.getCurrency().name())
                .riskScore(decision.riskScore())
                .riskLevel(decision.riskLevel())
                .status(decision.status())
                .reason(decision.reason())
                .evaluatedAt(LocalDateTime.now())
                .build();
        fraudTransactionRepository.save(transaction);

        FraudCheckResultEvent result = resultEvent(event, decision);
        fraudResultProducer.publish(result);

        log.info(
                "Fraud decision completed. transactionId={}, score={}, level={}, status={}",
                transactionId,
                decision.riskScore(),
                decision.riskLevel(),
                decision.status()
        );
    }

    private FraudCheckResultEvent previousDecisionEvent(
            PaymentInitiatedEvent event,
            FraudTransaction previousDecision) {
        FraudCheckResultEvent result = paymentDetails(event);
        result.setFraudStatus(previousDecision.getStatus());
        result.setRiskScore(previousDecision.getRiskScore());
        result.setRiskLevel(previousDecision.getRiskLevel());
        result.setReason(previousDecision.getReason());
        return result;
    }

    private FraudCheckResultEvent resultEvent(
            PaymentInitiatedEvent event,
            FraudDecisionAgent.FraudDecision decision) {
        FraudCheckResultEvent result = paymentDetails(event);
        result.setFraudStatus(decision.status());
        result.setRiskScore(decision.riskScore());
        result.setRiskLevel(decision.riskLevel());
        result.setReason(decision.reason());
        return result;
    }

    private FraudCheckResultEvent paymentDetails(PaymentInitiatedEvent event) {
        FraudCheckResultEvent result = new FraudCheckResultEvent();
        result.setEventId(event.getEventId());
        result.setTransactionId(event.getTransactionId());
        result.setEventTime(event.getEventTime());
        result.setSource(event.getSource());
        result.setSenderId(event.getSenderId());
        result.setReceiverId(event.getReceiverId());
        result.setAmount(event.getAmount());
        result.setCurrency(event.getCurrency());
        return result;
    }

    private void validateEvent(PaymentInitiatedEvent event) {

        if (event == null) {
            throw new IllegalArgumentException(
                    "PaymentInitiatedEvent cannot be null"
            );
        }

        if (isBlank(event.getTransactionId())) {
            throw new IllegalArgumentException(
                    "Transaction ID cannot be blank"
            );
        }

        if (event.getSenderId() == null) {
            throw new IllegalArgumentException(
                    "Sender ID cannot be blank"
            );
        }

        if (event.getReceiverId() == null) {
            throw new IllegalArgumentException(
                    "Receiver ID cannot be blank"
            );
        }

        if (event.getAmount() == null ||
                event.getAmount().compareTo(BigDecimal.ZERO) <= 0) {

            throw new IllegalArgumentException(
                    "Payment amount must be greater than zero"
            );
        }

        if (event.getCurrency() == null) {
            throw new IllegalArgumentException(
                    "Currency cannot be null"
            );
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}