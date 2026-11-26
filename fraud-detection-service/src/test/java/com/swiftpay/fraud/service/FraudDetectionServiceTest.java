package com.swiftpay.fraud.service;

import com.swiftpay.common.enums.CurrencyType;
import com.swiftpay.common.enums.FraudStatus;
import com.swiftpay.common.enums.RiskLevel;
import com.swiftpay.common.event.FraudCheckResultEvent;
import com.swiftpay.common.event.PaymentInitiatedEvent;
import com.swiftpay.fraud.entity.FraudTransaction;
import com.swiftpay.fraud.producer.FraudResultProducer;
import com.swiftpay.fraud.repository.FraudTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FraudDetectionServiceTest {

    @Mock
    private FraudDecisionAgent fraudDecisionAgent;

    @Mock
    private FraudResultProducer fraudResultProducer;

    @Mock
    private FraudTransactionRepository fraudTransactionRepository;

    @InjectMocks
    private FraudDetectionServiceImpl fraudDetectionService;

    private PaymentInitiatedEvent event;

    @BeforeEach
    void setUp() {
        event = new PaymentInitiatedEvent();
        event.setTransactionId("TXN-10001");
        event.setSenderId(1001L);
        event.setReceiverId(2001L);
        event.setAmount(new BigDecimal("5000.00"));
        event.setCurrency(CurrencyType.INR);
        lenient().when(fraudTransactionRepository.findByTransactionId("TXN-10001"))
                .thenReturn(Optional.empty());
    }

    @Test
    void shouldPublishAnApprovedDecision() {
        when(fraudDecisionAgent.evaluate(event))
                .thenReturn(new FraudDecisionAgent.FraudDecision(
                        20, RiskLevel.LOW, FraudStatus.APPROVED, "LOW_RISK"
                ));

        fraudDetectionService.evaluateTransaction(event);

        ArgumentCaptor<FraudCheckResultEvent> captor =
                ArgumentCaptor.forClass(FraudCheckResultEvent.class);
        verify(fraudTransactionRepository).save(any(FraudTransaction.class));
        verify(fraudResultProducer).publish(captor.capture());
        assertEquals(FraudStatus.APPROVED, captor.getValue().getFraudStatus());
        assertEquals(20, captor.getValue().getRiskScore());
    }

    @Test
    void shouldPublishABlockedDecision() {
        when(fraudDecisionAgent.evaluate(event))
                .thenReturn(new FraudDecisionAgent.FraudDecision(
                        85, RiskLevel.HIGH, FraudStatus.BLOCKED, "HIGH_TRANSACTION_AMOUNT"
                ));

        fraudDetectionService.evaluateTransaction(event);

        ArgumentCaptor<FraudCheckResultEvent> captor =
                ArgumentCaptor.forClass(FraudCheckResultEvent.class);
        verify(fraudResultProducer).publish(captor.capture());
        assertEquals(FraudStatus.BLOCKED, captor.getValue().getFraudStatus());
        assertEquals("HIGH_TRANSACTION_AMOUNT", captor.getValue().getReason());
    }

    @Test
    void shouldRepublishPersistedDecisionWithoutReevaluating() {
        FraudTransaction previousDecision = FraudTransaction.builder()
                .transactionId("TXN-10001")
                .riskScore(90)
                .riskLevel(RiskLevel.HIGH)
                .status(FraudStatus.BLOCKED)
                .reason("HIGH_TRANSACTION_AMOUNT")
                .build();
        when(fraudTransactionRepository.findByTransactionId("TXN-10001"))
                .thenReturn(Optional.of(previousDecision));

        fraudDetectionService.evaluateTransaction(event);

        verify(fraudResultProducer).publish(argThat(result ->
                result.getFraudStatus() == FraudStatus.BLOCKED
                        && result.getRiskScore() == 90
        ));
        verifyNoInteractions(fraudDecisionAgent);
        verify(fraudTransactionRepository, never()).save(any());
    }

    @Test
    void shouldRejectInvalidEventBeforeLookingUpDecision() {
        event.setAmount(BigDecimal.ZERO);

        assertThrows(
                IllegalArgumentException.class,
                () -> fraudDetectionService.evaluateTransaction(event)
        );

        verifyNoInteractions(
                fraudDecisionAgent,
                fraudResultProducer,
                fraudTransactionRepository
        );
    }
}
