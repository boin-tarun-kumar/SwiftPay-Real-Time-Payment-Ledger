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
public class NewReceiverRule implements FraudRule {

    private static final int NEW_RECEIVER_RISK_POINTS = 15;

    private final RedisTemplate<String, Object> redisTemplate;

    @org.springframework.beans.factory.annotation.Value(
            "${swiftpay.fraud.rules.receiver-history-days:30}")
    private long receiverHistoryDays;

    @Override
    public RuleResult evaluate(PaymentInitiatedEvent event) {

        if (event == null ||
                event.getSenderId() == null ||
                event.getReceiverId() == null) {

            return RuleResult.notTriggered();
        }

        /*
         * We maintain the receiver history for each sender.
         *
         * Redis Set:
         *
         * fraud:receivers:{senderId}
         *
         * Example:
         *
         * fraud:receivers:USER-1001
         *      -> USER-2001
         *      -> USER-2002
         *      -> USER-2005
         */
        String key =
                "fraud:receivers:"
                        + event.getSenderId();

        Long added = redisTemplate.opsForSet()
                .add(key, event.getReceiverId());

        if (added == null) {
            throw new IllegalStateException(
                    "Redis did not confirm receiver history update"
            );
        }

        if (added == 1) {

            /*
             * Store the receiver so future payments
             * from the same sender are recognized.
             */
            Boolean expirySet = redisTemplate.expire(
                    key,
                    Duration.ofDays(receiverHistoryDays)
            );
            if (!Boolean.TRUE.equals(expirySet)) {
                throw new IllegalStateException(
                        "Redis did not set the receiver history expiry"
                );
            }

            log.debug(
                    "New receiver detected. senderId={}, receiverId={}",
                    event.getSenderId(),
                    event.getReceiverId()
            );

            return RuleResult.triggered(
                    NEW_RECEIVER_RISK_POINTS,
                    "NEW_RECEIVER"
            );
        }

        return RuleResult.notTriggered();
    }

    @Override
    public String getRuleName() {
        return "NEW_RECEIVER_RULE";
    }
}