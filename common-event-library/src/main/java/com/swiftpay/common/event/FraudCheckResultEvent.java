package com.swiftpay.common.event;

import com.swiftpay.common.enums.FraudStatus;
import com.swiftpay.common.enums.RiskLevel;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class FraudCheckResultEvent extends PaymentInitiatedEvent {

    private FraudStatus fraudStatus;

    private Integer riskScore;

    private RiskLevel riskLevel;

    private String reason;
}
