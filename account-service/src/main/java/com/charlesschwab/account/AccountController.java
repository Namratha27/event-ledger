package com.charlesschwab.account;

import java.util.Map;
import javax.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AccountController {
    private static final Logger log = LoggerFactory.getLogger(AccountController.class);
    private final AccountService service;
    private final Metrics metrics;

    public AccountController(AccountService service, Metrics metrics) {
        this.service = service;
        this.metrics = metrics;
    }

    @PostMapping("/accounts/{accountId}/transactions")
    public TransactionResponse apply(@PathVariable String accountId, @Valid @RequestBody TransactionRequest request) {
        metrics.increment("POST /accounts/{accountId}/transactions");
        log.info("{{\"service\":\"account-service\",\"traceId\":\"{}\",\"event\":\"apply_transaction\",\"accountId\":\"{}\",\"eventId\":\"{}\"}}",
                MDC.get("traceId"), accountId, request.getEventId());
        return service.apply(accountId, request);
    }

    @GetMapping("/accounts/{accountId}/balance")
    public BalanceResponse balance(@PathVariable String accountId) {
        metrics.increment("GET /accounts/{accountId}/balance");
        return service.balance(accountId);
    }

    @GetMapping("/accounts/{accountId}")
    public AccountDetails details(@PathVariable String accountId) {
        metrics.increment("GET /accounts/{accountId}");
        return service.details(accountId);
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        metrics.increment("GET /health");
        return Map.of("status", "UP", "service", "account-service", "database", "H2");
    }

    @GetMapping("/metrics")
    public ResponseEntity<Map<String, Long>> metrics() {
        return ResponseEntity.ok(metrics.snapshot());
    }
}
