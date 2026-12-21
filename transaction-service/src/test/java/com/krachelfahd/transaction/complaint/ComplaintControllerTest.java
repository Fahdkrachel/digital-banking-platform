package com.krachelfahd.transaction.complaint;

import com.krachelfahd.transaction.complaint.ComplaintDtos.Decision;
import com.krachelfahd.transaction.complaint.ComplaintDtos.Open;
import com.krachelfahd.transaction.complaint.ComplaintDtos.View;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ComplaintController.class)
class ComplaintControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ComplaintService service;

    private View sample(ComplaintStatus status) {
        Instant now = Instant.parse("2026-01-15T10:00:00Z");
        return new View("REC-1", "TXN-1", "ACC-1", "Doublon", status,
                now, now.plusSeconds(172800), now.plusSeconds(1296000), null, null, null);
    }

    @Test
    void open_returnsCreated() throws Exception {
        when(service.open(any(Open.class))).thenReturn(sample(ComplaintStatus.OPEN));

        mockMvc.perform(post("/api/complaints")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "transactionId": "TXN-1",
                                  "description": "Doublon"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("REC-1"))
                .andExpect(jsonPath("$.status").value("OPEN"));
    }

    @Test
    void open_returnsBadRequestWhenInvalid() throws Exception {
        mockMvc.perform(post("/api/complaints")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "transactionId": " ",
                                  "description": ""
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void list_andGet_returnOkAndNotFound() throws Exception {
        when(service.list()).thenReturn(List.of(sample(ComplaintStatus.OPEN)));
        when(service.get("REC-1")).thenReturn(sample(ComplaintStatus.OPEN));
        when(service.get("REC-404")).thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Dossier introuvable"));

        mockMvc.perform(get("/api/complaints"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("REC-1"));

        mockMvc.perform(get("/api/complaints/REC-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionId").value("TXN-1"));

        mockMvc.perform(get("/api/complaints/REC-404"))
                .andExpect(status().isNotFound());
    }

    @Test
    void review_accept_andReject_delegateToService() throws Exception {
        when(service.review("REC-1")).thenReturn(sample(ComplaintStatus.IN_REVIEW));
        when(service.decide(eq("REC-1"), any(Decision.class), eq(true))).thenReturn(sample(ComplaintStatus.ACCEPTED));
        when(service.decide(eq("REC-1"), any(Decision.class), eq(false))).thenReturn(sample(ComplaintStatus.REJECTED));

        mockMvc.perform(post("/api/complaints/REC-1/review"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_REVIEW"));

        mockMvc.perform(post("/api/complaints/REC-1/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "reason": "Validé", "reviewer": "analyste-1" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        mockMvc.perform(post("/api/complaints/REC-1/reject")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "reason": "Non fondé", "reviewer": "analyste-1" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));
    }
}
