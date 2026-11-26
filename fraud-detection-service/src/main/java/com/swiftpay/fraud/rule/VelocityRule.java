package com.swiftpay.fraud.rule;

import com.swiftpay.common.event.PaymentInitiatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@RequiredArgsConstructor
@Slf4j
public class VelocityRule implements FraudRule {

    private static final int HIGH_VELOCITY_RISK_POINTS = 40;

    private static final int MEDIUM_VELOCITY_RISK_POINTS = 20;

    private final RedisTemplate<String, Object> redisTemplate;

    @org.springframework.beans.factory.annotation.Value(
            "${swiftpay.fraud.rules.high-velocity-threshold:5}")
    private long highVelocityThreshold;

    @org.springframework.beans.factory.annotation.Value(
            "${swiftpay.fraud.rules.medium-velocity-threshold:3}")
    private long mediumVelocityThreshold;

    @org.springframework.beans.factory.annotation.Value(
            "${swiftpay.fraud.rules.velocity-window-seconds:60}")
    private long velocityWindowSeconds;

    @Override
    public RuleResult evaluate(PaymentInitiatedEvent event) {

        if (event == null || event.getSenderId() == null) {
            return RuleResult.notTriggered();
        }

        String key =
                "fraud:velocity:sender:"
                        + event.getSenderId();

        Long transactionCount =
                redisTemplate.opsForValue().increment(key);

        if (transactionCount == null) {
            throw new IllegalStateException(
                    "Redis did not return a sender velocity count"
            );
        }

        /*
         * Set TTL only when the counter is first created.
         *
         * Example:
         *
         * Transaction 1 -> count 1 -> TTL 60 sec
         * Transaction 2 -> count 2
         * Transaction 3 -> count 3
         * ...
         */
        if (transactionCount == 1) {
            Boolean expirySet = redisTemplate.expire(
                    key,
                    Duration.ofSeconds(velocityWindowSeconds)
            );
            if (!Boolean.TRUE.equals(expirySet)) {
                throw new IllegalStateException(
                        "Redis did not set the sender velocity expiry"
                );
            }
        }

        log.debug(
                "Sender transaction velocity. senderId={}, count={}",
                event.getSenderId(),
                transactionCount
        );

        if (transactionCount > highVelocityThreshold) {

            return RuleResult.triggered(
                    HIGH_VELOCITY_RISK_POINTS,
                    "HIGH_TRANSACTION_VELOCITY"
            );
        }

        if (transactionCount > mediumVelocityThreshold) {

            return RuleResult.triggered(
                    MEDIUM_VELOCITY_RISK_POINTS,
                    "MEDIUM_TRANSACTION_VELOCITY"
            );
        }

        return RuleResult.notTriggered();
    }

    @Override
    public String getRuleName() {
        return "VELOCITY_RULE";
    }
}