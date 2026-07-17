package com.charlesschwab.account;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:accountcontrollertest;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class AccountControllerTest {
    @Autowired
    private MockMvc mvc;

    @Test
    void returnsAccountDetailsWithChronologicalTransactionHistory() throws Exception {
        mvc.perform(post("/accounts/acct-details/transactions").contentType(MediaType.APPLICATION_JSON)
                .content(transactionJson("evt-details-late", "DEBIT", "40.00", "2026-05-15T14:05:00Z")))
                .andExpect(status().isOk());
        mvc.perform(post("/accounts/acct-details/transactions").contentType(MediaType.APPLICATION_JSON)
                .content(transactionJson("evt-details-early", "CREDIT", "150.00", "2026-05-15T14:02:00Z")))
                .andExpect(status().isOk());

        mvc.perform(get("/accounts/acct-details"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountId").value("acct-details"))
                .andExpect(jsonPath("$.balance").value(110.00))
                .andExpect(jsonPath("$.recentTransactions[0].eventId").value("evt-details-early"))
                .andExpect(jsonPath("$.recentTransactions[1].eventId").value("evt-details-late"));
    }

    private String transactionJson(String eventId, String type, String amount, String timestamp) {
        return """
                {
                  "eventId": "%s",
                  "type": "%s",
                  "amount": %s,
                  "currency": "USD",
                  "eventTimestamp": "%s"
                }
                """.formatted(eventId, type, amount, timestamp);
    }
}
