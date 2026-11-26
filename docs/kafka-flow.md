# Kafka Event Flow

## Topics

1. payment-initiated
2. fraud-check-result
3. payment-completed
4. payment-failed

---

## Payment Flow

Gateway Service

↓ Publish

payment-initiated

↓

Fraud Detection Service

↓ evaluate with risk tools, persist decision

fraud-check-result

↓

Ledger Service (approved payments only)

↓

Debit Sender

Credit Receiver

↓

Publish Result

↓

payment-completed

or

payment-failed

↓

Analytics Service

Blocked fraud decisions are published to `payment-failed` by the ledger service and are never applied to account balances.

---

## Sample PaymentInitiated Event

```json
{
  "transactionId": "TXN-1001",
  "senderId": 101,
  "receiverId": 202,
  "amount": 500,
  "currency": "INR",
  "status": "PENDING"
}
```

---

## Sample PaymentCompleted Event

```json
{
  "transactionId": "TXN-1001",
  "status": "COMPLETED",
  "processedAt": "2026-05-31T10:00:00"
}
```

## Sample FraudCheckResult Event

The fraud service publishes this event to `fraud-check-result`. The ledger settles only `APPROVED` decisions.

```json
{
  "transactionId": "TXN-1001",
  "senderId": 101,
  "receiverId": 202,
  "amount": 500,
  "currency": "INR",
  "fraudStatus": "APPROVED",
  "riskScore": 15,
  "riskLevel": "LOW",
  "reason": "NEW_RECEIVER"
}
```