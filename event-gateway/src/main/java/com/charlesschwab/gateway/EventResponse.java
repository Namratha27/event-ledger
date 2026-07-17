package com.charlesschwab.gateway;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

public class EventResponse {
    private static final ObjectMapper mapper = new ObjectMapper();
    private final String eventId;
    private final String accountId;
    private final EventType type;
    private final BigDecimal amount;
    private final String currency;
    private final Instant eventTimestamp;
    private final Map<String, Object> metadata;
    private final EventStatus status;

    public EventResponse(EventEntity entity) {
        this.eventId = entity.getEventId();
        this.accountId = entity.getAccountId();
        this.type = entity.getType();
        this.amount = entity.getAmount();
        this.currency = entity.getCurrency();
        this.eventTimestamp = entity.getEventTimestamp();
        this.metadata = readMetadata(entity.getMetadataJson());
        this.status = entity.getStatus();
    }

    private Map<String, Object> readMetadata(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return mapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ignored) {
            return Map.of();
        }
    }

    public String getEventId() { return eventId; }
    public String getAccountId() { return accountId; }
    public EventType getType() { return type; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public Instant getEventTimestamp() { return eventTimestamp; }
    public Map<String, Object> getMetadata() { return metadata; }
    public EventStatus getStatus() { return status; }
}
