CREATE TABLE fraud_transactions (
    id BIGSERIAL PRIMARY KEY,
    transaction_id VARCHAR(100) NOT NULL UNIQUE,
    sender_id VARCHAR(100) NOT NULL,
    receiver_id VARCHAR(100) NOT NULL,
    amount NUMERIC(19, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    risk_score INTEGER NOT NULL,
    risk_level VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    evaluated_at TIMESTAMP NOT NULL
);

CREATE INDEX idx_fraud_sender_id ON fraud_transactions (sender_id);
CREATE INDEX idx_fraud_status ON fraud_transactions (status);
CREATE INDEX idx_fraud_evaluated_at ON fraud_transactions (evaluated_at);
