package com.charlesschwab.gateway;

import java.math.BigDecimal;
import java.time.Instant;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.Id;
import javax.persistence.Lob;
import javax.persistence.Table;

@Entity
@Table(name = "events")
public class EventEntity {
    @Id
    private String eventId;
    private String accountId;
    @Enumerated(EnumType.STRING)
    private EventType type;
    private BigDecimal amount;
    private String currency;
    private Instant eventTimestamp;
    @Lob
    @Column(length = 4096)
    private String metadataJson;
    @Enumerated(EnumType.STRING)
    private EventStatus status;

    protected EventEntity() {
    }

    public EventEntity(EventRequest request, String metadataJson) {
        this.eventId = request.getEventId();
        this.accountId = request.getAccountId();
        this.type = request.getType();
        this.amount = request.getAmount();
        this.currency = request.getCurrency();
        this.eventTimestamp = request.getEventTimestamp();
        this.metadataJson = metadataJson;
        this.status = EventStatus.APPLIED;
    }

    public String getEventId() { return eventId; }
    public String getAccountId() { return accountId; }
    public EventType getType() { return type; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public Instant getEventTimestamp() { return eventTimestamp; }
    public String getMetadataJson() { return metadataJson; }
    public EventStatus getStatus() { return status; }
}
