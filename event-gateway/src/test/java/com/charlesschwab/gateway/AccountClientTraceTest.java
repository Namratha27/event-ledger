package com.charlesschwab.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

class AccountClientTraceTest {
    @Test
    void propagatesTraceIdToAccountService() {
        RestTemplate restTemplate = new RestTemplateBuilder().build();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        AccountClient client = new AccountClient(restTemplate, "http://account-service");
        MDC.put("traceId", "trace-abc");

        server.expect(requestTo("http://account-service/accounts/acct-1/transactions"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(TraceFilter.TRACE_HEADER, "trace-abc"))
                .andRespond(withStatus(HttpStatus.OK).contentType(MediaType.APPLICATION_JSON).body("{}"));

        client.apply(request());

        server.verify();
        assertThat(MDC.get("traceId")).isEqualTo("trace-abc");
        MDC.clear();
    }

    @Test
    void propagatesTraceIdOnBalanceLookup() {
        RestTemplate restTemplate = new RestTemplateBuilder().build();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        AccountClient client = new AccountClient(restTemplate, "http://account-service");
        MDC.put("traceId", "trace-balance");

        server.expect(requestTo("http://account-service/accounts/acct-1/balance"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(TraceFilter.TRACE_HEADER, "trace-balance"))
                .andRespond(withStatus(HttpStatus.OK).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"accountId\":\"acct-1\",\"balance\":10.00,\"currency\":\"USD\"}"));

        client.balance("acct-1");

        server.verify();
        MDC.clear();
    }

    @Test
    void retriesAccountApplyThreeTimesBeforeFailing() {
        RestTemplate restTemplate = new RestTemplateBuilder().build();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        AccountClient client = new AccountClient(restTemplate, "http://account-service");
        MDC.put("traceId", "trace-retry");

        for (int attempt = 0; attempt < AccountClient.MAX_ATTEMPTS; attempt++) {
            server.expect(requestTo("http://account-service/accounts/acct-1/transactions"))
                    .andExpect(method(HttpMethod.POST))
                    .andExpect(header(TraceFilter.TRACE_HEADER, "trace-retry"))
                    .andRespond(withServerError());
        }

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> client.apply(request()))
                .isInstanceOf(AccountServiceUnavailableException.class)
                .hasMessageContaining("after retries");

        server.verify();
        MDC.clear();
    }

    @Test
    void doesNotRetryAccountServiceClientRejections() {
        RestTemplate restTemplate = new RestTemplateBuilder().build();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        AccountClient client = new AccountClient(restTemplate, "http://account-service");
        MDC.put("traceId", "trace-rejected");

        server.expect(requestTo("http://account-service/accounts/acct-1/transactions"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(TraceFilter.TRACE_HEADER, "trace-rejected"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":\"invalid transaction\"}"));

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> client.apply(request()))
                .isInstanceOf(AccountServiceRejectedException.class)
                .hasMessageContaining("rejected");

        server.verify();
        MDC.clear();
    }

    private EventRequest request() {
        EventRequest request = new EventRequest();
        request.setEventId("evt-trace");
        request.setAccountId("acct-1");
        request.setType(EventType.CREDIT);
        request.setAmount(new BigDecimal("10.00"));
        request.setCurrency("USD");
        request.setEventTimestamp(Instant.parse("2026-05-15T14:02:11Z"));
        return request;
    }
}
