package com.charlesschwab.account;

import java.math.BigDecimal;
import java.time.Instant;

public class TransactionResponse {
    private final String eventId;
    private final String accountId;
    private final TransactionType type;
    private final BigDecimal amount;
    private final String currency;
    private final Instant eventTimestamp;

    public TransactionResponse(TransactionEntity entity) {
        this.eventId = entity.getEventId();
        this.accountId = entity.getAccountId();
        this.type = entity.getType();
        this.amount = entity.getAmount();
        this.currency = entity.getCurrency();
        this.eventTimestamp = entity.getEventTimestamp();
    }

    public String getEventId() { return eventId; }
    public String getAccountId() { return accountId; }
    public TransactionType getType() { return type; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public Instant getEventTimestamp() { return eventTimestamp; }
}
