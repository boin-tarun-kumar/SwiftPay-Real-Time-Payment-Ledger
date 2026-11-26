package com.swiftpay.ledger.service;

import com.swiftpay.common.event.PaymentInitiatedEvent;
import com.swiftpay.common.event.FraudCheckResultEvent;

public interface LedgerService {

    void processPayment(
            PaymentInitiatedEvent event);

    void rejectPayment(
            FraudCheckResultEvent event,
            String reason);
}