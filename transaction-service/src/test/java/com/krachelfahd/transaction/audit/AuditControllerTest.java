package com.krachelfahd.transaction.audit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuditController.class)
class AuditControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuditRepository repository;

    @Test
    void transaction_returnsChronologicalAuditHistory() throws Exception {
        Instant t0 = Instant.parse("2026-01-15T10:00:00Z");
        Instant t1 = Instant.parse("2026-01-15T10:01:00Z");
        Instant t2 = Instant.parse("2026-01-15T10:05:00Z");
        when(repository.findByTransactionIdOrderByOccurredAtAsc("TXN-1")).thenReturn(List.of(
                new AuditEntry("TXN-1", null, "PENDING", null, "NON_RENSEIGNE", t0),
                new AuditEntry("TXN-1", "PENDING", "COMPLETED", null, "system", t1),
                new AuditEntry("TXN-1", "COMPLETED", "REVERSED", "Doublon", "analyste-1", t2)
        ));

        mockMvc.perform(get("/api/audit/transactions/TXN-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].newStatus").value("PENDING"))
                .andExpect(jsonPath("$[1].newStatus").value("COMPLETED"))
                .andExpect(jsonPath("$[2].newStatus").value("REVERSED"));
    }

    @Test
    void transaction_returnsEmptyListForUnknownId() throws Exception {
        when(repository.findByTransactionIdOrderByOccurredAtAsc("TXN-UNKNOWN")).thenReturn(List.of());

        mockMvc.perform(get("/api/audit/transactions/TXN-UNKNOWN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void list_returnsAllAuditEntries() throws Exception {
        when(repository.findAll()).thenReturn(List.of(
                new AuditEntry("TXN-1", null, "PENDING", null, "NON_RENSEIGNE", Instant.parse("2026-01-15T10:00:00Z"))
        ));

        mockMvc.perform(get("/api/audit/transactions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].transactionId").value("TXN-1"));
    }
}
