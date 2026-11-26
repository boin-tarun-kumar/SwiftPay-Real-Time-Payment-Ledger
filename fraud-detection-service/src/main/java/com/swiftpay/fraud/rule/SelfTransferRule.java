package com.swiftpay.fraud.rule;

import com.swiftpay.common.event.PaymentInitiatedEvent;
import org.springframework.stereotype.Component;

@Component
public class SelfTransferRule implements FraudRule {

    private static final int RISK_POINTS = 30;

    @Override
    public RuleResult evaluate(PaymentInitiatedEvent event) {
        if (event.getSenderId() != null
                && event.getSenderId().equals(event.getReceiverId())) {
            return RuleResult.triggered(RISK_POINTS, "SELF_TRANSFER");
        }

        return RuleResult.notTriggered();
    }

    @Override
    public String getRuleName() {
        return "SELF_TRANSFER_RULE";
    }
}
