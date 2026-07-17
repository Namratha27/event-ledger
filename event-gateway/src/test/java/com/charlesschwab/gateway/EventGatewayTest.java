package com.charlesschwab.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:eventgatewaytest;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class EventGatewayTest {
    @Autowired
    private MockMvc mvc;

    @MockBean
    private AccountClient accountClient;

    @Test
    void submitsEventOnceAndReturnsOriginalOnDuplicate() throws Exception {
        String body = eventJson("evt-100", "acct-1", "CREDIT", "150.00", "2026-05-15T14:02:11Z");

        mvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.eventId").value("evt-100"));

        mvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Idempotent-Replay", "true"))
                .andExpect(jsonPath("$.eventId").value("evt-100"));

        verify(accountClient, times(1)).apply(any(EventRequest.class));
    }

    @Test
    void listsAccountEventsByEventTimestamp() throws Exception {
        mvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON)
                .content(eventJson("evt-late", "acct-2", "CREDIT", "20.00", "2026-05-15T14:05:00Z")))
                .andExpect(status().isCreated());
        mvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON)
                .content(eventJson("evt-early", "acct-2", "DEBIT", "5.00", "2026-05-15T14:01:00Z")))
                .andExpect(status().isCreated());

        mvc.perform(get("/events?account=acct-2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].eventId").value("evt-early"))
                .andExpect(jsonPath("$[1].eventId").value("evt-late"));
    }

    @Test
    void rejectsInvalidEvents() throws Exception {
        String body = eventJson("evt-bad", "acct-3", "CREDIT", "0.00", "2026-05-15T14:02:11Z");

        mvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value(org.hamcrest.Matchers.containsString("amount")));
    }

    @Test
    void returnsServiceUnavailableWhenAccountServiceFailsAndLocalReadsStillWork() throws Exception {
        doThrow(new AccountServiceUnavailableException("Account Service is unavailable after retries", new RuntimeException()))
                .when(accountClient).apply(any(EventRequest.class));

        mvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON)
                .content(eventJson("evt-down", "acct-4", "CREDIT", "10.00", "2026-05-15T14:02:11Z")))
                .andExpect(status().isServiceUnavailable());

        mvc.perform(get("/events?account=acct-2"))
                .andExpect(status().isOk());
    }

    @Test
    void returnsAndPropagatesTraceHeaderAtGatewayBoundary() throws Exception {
        mvc.perform(get("/health").header(TraceFilter.TRACE_HEADER, "trace-test-123"))
                .andExpect(status().isOk())
                .andExpect(header().string(TraceFilter.TRACE_HEADER, "trace-test-123"));
    }

    private String eventJson(String eventId, String accountId, String type, String amount, String timestamp) {
        assertThat(Instant.parse(timestamp)).isNotNull();
        assertThat(new BigDecimal(amount)).isNotNull();
        return """
                {
                  "eventId": "%s",
                  "accountId": "%s",
                  "type": "%s",
                  "amount": %s,
                  "currency": "USD",
                  "eventTimestamp": "%s",
                  "metadata": {"source": "test"}
                }
                """.formatted(eventId, accountId, type, amount, timestamp);
    }
}
