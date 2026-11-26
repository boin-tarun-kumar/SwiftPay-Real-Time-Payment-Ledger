package com.swiftpay.ledger.consumer;

import com.swiftpay.common.enums.FraudStatus;
import com.swiftpay.common.event.FraudCheckResultEvent;
import com.swiftpay.ledger.service.LedgerService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@ExtendWith(MockitoExtension.class)
class PaymentInitiatedConsumerTest {

    @Mock
    private LedgerService ledgerService;

    @InjectMocks
    private PaymentInitiatedConsumer consumer;

    @Test
    void shouldSettleApprovedFraudDecision() {
        FraudCheckResultEvent event = new FraudCheckResultEvent();
        event.setTransactionId("TXN-1001");
        event.setFraudStatus(FraudStatus.APPROVED);

        consumer.consume(event);

        verify(ledgerService).processPayment(event);
        verifyNoMoreInteractions(ledgerService);
    }

    @Test
    void shouldRejectBlockedFraudDecision() {
        FraudCheckResultEvent event = new FraudCheckResultEvent();
        event.setTransactionId("TXN-1002");
        event.setFraudStatus(FraudStatus.BLOCKED);
        event.setReason("HIGH_TRANSACTION_AMOUNT");

        consumer.consume(event);

        verify(ledgerService).rejectPayment(event, "HIGH_TRANSACTION_AMOUNT");
    }

    @Test
    void shouldRejectDecisionWithoutStatus() {
        assertThrows(
                IllegalArgumentException.class,
                () -> consumer.consume(new FraudCheckResultEvent())
        );
        verifyNoInteractions(ledgerService);
    }
}
