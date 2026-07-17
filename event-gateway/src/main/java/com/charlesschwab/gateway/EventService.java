package com.charlesschwab.gateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventService {
    private final EventRepository events;
    private final AccountClient accountClient;
    private final ObjectMapper mapper;

    public EventService(EventRepository events, AccountClient accountClient, ObjectMapper mapper) {
        this.events = events;
        this.accountClient = accountClient;
        this.mapper = mapper;
    }

    @Transactional
    public CreatedEvent submit(EventRequest request) {
        return events.findById(request.getEventId())
                .map(existing -> new CreatedEvent(new EventResponse(existing), true))
                .orElseGet(() -> create(request));
    }

    private CreatedEvent create(EventRequest request) {
        accountClient.apply(request);
        EventEntity saved = events.save(new EventEntity(request, metadataJson(request)));
        return new CreatedEvent(new EventResponse(saved), false);
    }

    @Transactional(readOnly = true)
    public EventResponse get(String eventId) {
        return events.findById(eventId).map(EventResponse::new).orElseThrow(() -> new EventNotFoundException(eventId));
    }

    @Transactional(readOnly = true)
    public List<EventResponse> byAccount(String accountId) {
        return events.findByAccountIdOrderByEventTimestampAsc(accountId).stream().map(EventResponse::new)
                .collect(Collectors.toList());
    }

    private String metadataJson(EventRequest request) {
        try {
            return mapper.writeValueAsString(request.getMetadata() == null ? java.util.Map.of() : request.getMetadata());
        } catch (Exception ex) {
            return "{}";
        }
    }
}
