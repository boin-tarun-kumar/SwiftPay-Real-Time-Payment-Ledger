package com.swiftpay.fraud.service;

import com.swiftpay.common.enums.FraudStatus;
import com.swiftpay.common.enums.RiskLevel;
import com.swiftpay.common.event.PaymentInitiatedEvent;
import com.swiftpay.fraud.rule.FraudRule;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RiskScoreServiceTest {

    @Test
    void shouldCombineRuleEvidenceAndBlockHighRiskPayment() {
        FraudRule amountRule = rule(
                FraudRule.RuleResult.triggered(50, "HIGH_TRANSACTION_AMOUNT")
        );
        FraudRule velocityRule = rule(
                FraudRule.RuleResult.triggered(40, "HIGH_TRANSACTION_VELOCITY")
        );
        FraudDecisionAgent agent = new FraudDecisionAgent(
                List.of(amountRule, velocityRule)
        );

        FraudDecisionAgent.FraudDecision decision =
                agent.evaluate(new PaymentInitiatedEvent());

        assertEquals(90, decision.riskScore());
        assertEquals(RiskLevel.HIGH, decision.riskLevel());
        assertEquals(FraudStatus.BLOCKED, decision.status());
        assertEquals(
                "HIGH_TRANSACTION_AMOUNT,HIGH_TRANSACTION_VELOCITY",
                decision.reason()
        );
    }

    @Test
    void shouldCapCombinedScoreAndBlockHighRisk() {
        FraudRule rule = rule(
                FraudRule.RuleResult.triggered(120, "SIGNAL")
        );
        FraudDecisionAgent agent = new FraudDecisionAgent(List.of(rule));
        ReflectionTestUtils.setField(agent, "maximumRiskScore", 100);

        FraudDecisionAgent.FraudDecision decision =
                agent.evaluate(new PaymentInitiatedEvent());

        assertEquals(100, decision.riskScore());
        assertEquals(FraudStatus.BLOCKED, decision.status());
    }

    @Test
    void shouldApproveTransactionWithNoTriggeredRules() {
        FraudDecisionAgent agent = new FraudDecisionAgent(List.of());

        FraudDecisionAgent.FraudDecision decision =
                agent.evaluate(new PaymentInitiatedEvent());

        assertEquals(0, decision.riskScore());
        assertEquals(RiskLevel.LOW, decision.riskLevel());
        assertEquals(FraudStatus.APPROVED, decision.status());
        assertEquals("NO_RISK_RULES_TRIGGERED", decision.reason());
    }

    private FraudRule rule(FraudRule.RuleResult result) {
        return new FraudRule() {
            @Override
            public RuleResult evaluate(PaymentInitiatedEvent event) {
                return result;
            }

            @Override
            public String getRuleName() {
                return "TEST_RULE";
            }
        };
    }
}
