package com.charlesschwab.gateway;

import java.util.List;
import java.util.Map;
import javax.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class EventController {
    private static final Logger log = LoggerFactory.getLogger(EventController.class);
    private final EventService eventService;
    private final AccountClient accountClient;
    private final Metrics metrics;

    public EventController(EventService eventService, AccountClient accountClient, Metrics metrics) {
        this.eventService = eventService;
        this.accountClient = accountClient;
        this.metrics = metrics;
    }

    @PostMapping("/events")
    public ResponseEntity<EventResponse> submit(@Valid @RequestBody EventRequest request) {
        metrics.increment("POST /events");
        log.info("{{\"service\":\"event-gateway\",\"traceId\":\"{}\",\"event\":\"submit_event\",\"eventId\":\"{}\"}}",
                MDC.get("traceId"), request.getEventId());
        CreatedEvent created = eventService.submit(request);
        return ResponseEntity.status(created.isDuplicate() ? HttpStatus.OK : HttpStatus.CREATED)
                .header("X-Idempotent-Replay", Boolean.toString(created.isDuplicate()))
                .body(created.getEvent());
    }

    @GetMapping("/events/{id}")
    public EventResponse get(@PathVariable String id) {
        metrics.increment("GET /events/{id}");
        return eventService.get(id);
    }

    @GetMapping(value = "/events", params = "account")
    public List<EventResponse> list(@RequestParam String account) {
        metrics.increment("GET /events?account");
        return eventService.byAccount(account);
    }

    @GetMapping("/accounts/{accountId}/balance")
    public Object balance(@PathVariable String accountId) {
        metrics.increment("GET /accounts/{accountId}/balance");
        return accountClient.balance(accountId);
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        metrics.increment("GET /health");
        return Map.of("status", "UP", "service", "event-gateway", "database", "H2");
    }

    @GetMapping("/metrics")
    public Map<String, Long> metrics() {
        return metrics.snapshot();
    }
}
