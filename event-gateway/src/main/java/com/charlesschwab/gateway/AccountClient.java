package com.charlesschwab.gateway;

import java.util.Map;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

@Component
public class AccountClient {
    public static final int MAX_ATTEMPTS = 3;
    public static final long BACKOFF_BASE_MILLIS = 100L;

    private final RestTemplate restTemplate;
    private final String accountServiceUrl;

    public AccountClient(RestTemplate restTemplate,
            @Value("${account.service.url:http://localhost:8081}") String accountServiceUrl) {
        this.restTemplate = restTemplate;
        this.accountServiceUrl = accountServiceUrl;
    }

    public void apply(EventRequest event) {
        Map<String, Object> body = Map.of(
                "eventId", event.getEventId(),
                "type", event.getType().name(),
                "amount", event.getAmount(),
                "currency", event.getCurrency(),
                "eventTimestamp", event.getEventTimestamp().toString());
        postWithRetry("/accounts/" + event.getAccountId() + "/transactions", body);
    }

    public Object balance(String accountId) {
        try {
            return restTemplate.exchange(accountServiceUrl + "/accounts/" + accountId + "/balance", HttpMethod.GET,
                    new HttpEntity<>(traceHeaders()), Object.class).getBody();
        } catch (HttpStatusCodeException ex) {
            if (ex.getStatusCode().is4xxClientError()) {
                throw new AccountServiceRejectedException("Account Service rejected the balance request", ex);
            }
            throw new AccountServiceUnavailableException("Account Service is unreachable", ex);
        } catch (RestClientException ex) {
            throw new AccountServiceUnavailableException("Account Service is unreachable", ex);
        }
    }

    private void postWithRetry(String path, Object body) {
        RuntimeException last = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                restTemplate.postForEntity(accountServiceUrl + path, new HttpEntity<>(body, traceHeaders()), Void.class);
                return;
            } catch (HttpStatusCodeException ex) {
                if (ex.getStatusCode().is4xxClientError()) {
                    throw new AccountServiceRejectedException("Account Service rejected the transaction request", ex);
                }
                last = ex;
                sleep(BACKOFF_BASE_MILLIS * attempt);
            } catch (RestClientException ex) {
                last = ex;
                sleep(BACKOFF_BASE_MILLIS * attempt);
            }
        }
        throw new AccountServiceUnavailableException("Account Service is unavailable after retries", last);
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AccountServiceUnavailableException("Interrupted while retrying Account Service", ex);
        }
    }

    private HttpHeaders traceHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.set(TraceFilter.TRACE_HEADER, MDC.get("traceId"));
        return headers;
    }
}
