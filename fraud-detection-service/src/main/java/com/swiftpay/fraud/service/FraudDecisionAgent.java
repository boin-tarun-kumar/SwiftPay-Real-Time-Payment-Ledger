package com.swiftpay.fraud.service;

import com.swiftpay.common.enums.FraudStatus;
import com.swiftpay.common.enums.RiskLevel;
import com.swiftpay.common.event.PaymentInitiatedEvent;
import com.swiftpay.fraud.rule.FraudRule;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class FraudDecisionAgent {

    private final List<FraudRule> tools;

    @Value("${swiftpay.fraud.risk.medium-threshold:40}")
    private int mediumRiskThreshold = 40;

    @Value("${swiftpay.fraud.risk.high-threshold:70}")
    private int highRiskThreshold = 70;

    @Value("${swiftpay.fraud.risk.maximum-score:100}")
    private int maximumRiskScore = 100;

    public FraudDecision evaluate(PaymentInitiatedEvent event) {
        if (mediumRiskThreshold < 0
                || highRiskThreshold <= mediumRiskThreshold
                || maximumRiskScore < highRiskThreshold) {
            throw new IllegalStateException(
                    "Fraud risk thresholds are not configured consistently"
            );
        }

        long score = 0;
        List<String> evidence = new ArrayList<>();

        for (FraudRule tool : tools.stream()
                .sorted(Comparator.comparing(FraudRule::getRuleName))
                .toList()) {
            FraudRule.RuleResult result = tool.evaluate(event);
            if (result == null || result.riskPoints() < 0
                    || (result.triggered() && result.reason() == null)) {
                throw new IllegalStateException(
                        "Fraud tool returned an invalid result: " + tool.getRuleName()
                );
            }

            if (result.triggered()) {
                score += result.riskPoints();
                evidence.add(result.reason());
            }
        }

        score = Math.min(score, maximumRiskScore);
        RiskLevel riskLevel = score < mediumRiskThreshold
                ? RiskLevel.LOW
                : score < highRiskThreshold ? RiskLevel.MEDIUM : RiskLevel.HIGH;
        FraudStatus status = riskLevel == RiskLevel.HIGH
                ? FraudStatus.BLOCKED
                : FraudStatus.APPROVED;
        String reason = evidence.isEmpty()
                ? "NO_RISK_RULES_TRIGGERED"
                : String.join(",", evidence);

        return new FraudDecision((int) score, riskLevel, status, reason);
    }

    public record FraudDecision(
            int riskScore,
            RiskLevel riskLevel,
            FraudStatus status,
            String reason
    ) {
    }
}
