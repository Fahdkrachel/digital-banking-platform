package com.krachelfahd.kguard.service;

import com.krachelfahd.kguard.dto.RiskDtos.*;
import com.krachelfahd.kguard.model.ReviewStatus;
import com.krachelfahd.kguard.model.RiskAssessment;
import com.krachelfahd.kguard.model.RiskLevel;
import com.krachelfahd.kguard.repository.RiskAssessmentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RiskAssessmentServiceTest {

    @Mock
    private RiskAssessmentRepository repository;

    @Mock
    private RiskScoringService scoring;

    @InjectMocks
    private RiskAssessmentService service;

    private Assess sampleRequest() {
        return new Assess("TXN-1", "ACC-1", "Salma", "NATIONAL_TRANSFER",
                new BigDecimal("1000.00"), "Casablanca", "Casablanca");
    }

    private RiskAssessment savedAssessment(String id, int score) {
        return new RiskAssessment(id, "ACC-1", "Salma", "NATIONAL_TRANSFER",
                new BigDecimal("1000.00"), score, "signal", Instant.parse("2026-01-15T12:00:00Z"));
    }

    private void assertStatus(Runnable action, HttpStatus expectedStatus) {
        assertThatThrownBy(action::run)
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(expectedStatus);
    }

    @Test
    void assess_scoresAndSavesNewAssessment() {
        when(repository.findById("TXN-1")).thenReturn(Optional.empty());
        when(repository.findByAccountIdAndCreatedAtAfter(eq("ACC-1"), any(Instant.class))).thenReturn(List.of());
        when(scoring.score(eq(sampleRequest()), eq(List.of()), any(Instant.class)))
                .thenReturn(new RiskScoringService.Score(40, "Nouveau bénéficiaire +20; Montant élevé +20"));
        when(repository.save(any(RiskAssessment.class))).thenAnswer(inv -> inv.getArgument(0));

        Assessment response = service.assess(sampleRequest());

        assertThat(response.transactionId()).isEqualTo("TXN-1");
        assertThat(response.score()).isEqualTo(40);
        assertThat(response.level()).isEqualTo(RiskLevel.MODERATE);
        assertThat(response.reviewStatus()).isEqualTo(ReviewStatus.AWAITING_CONFIRMATION);
        verify(repository).save(any(RiskAssessment.class));
    }

    @Test
    void assess_isIdempotentWhenSamePayloadReplayed() {
        RiskAssessment existing = savedAssessment("TXN-1", 20);
        when(repository.findById("TXN-1")).thenReturn(Optional.of(existing));

        Assessment response = service.assess(sampleRequest());

        assertThat(response.transactionId()).isEqualTo("TXN-1");
        assertThat(response.score()).isEqualTo(20);
        verify(repository, never()).save(any());
        verifyNoInteractions(scoring);
    }

    @Test
    void assess_throwsConflictWhenTransactionIdReusedWithDifferentPayload() {
        RiskAssessment existing = savedAssessment("TXN-1", 20);
        when(repository.findById("TXN-1")).thenReturn(Optional.of(existing));

        Assess differentAmount = new Assess("TXN-1", "ACC-1", "Salma", "NATIONAL_TRANSFER",
                new BigDecimal("9999.00"), null, null);
        Assess differentAccount = new Assess("TXN-1", "ACC-2", "Salma", "NATIONAL_TRANSFER",
                new BigDecimal("1000.00"), null, null);
        Assess differentType = new Assess("TXN-1", "ACC-1", "Salma", "CARD_PAYMENT",
                new BigDecimal("1000.00"), null, null);

        assertStatus(() -> service.assess(differentAmount), HttpStatus.CONFLICT);
        assertStatus(() -> service.assess(differentAccount), HttpStatus.CONFLICT);
        assertStatus(() -> service.assess(differentType), HttpStatus.CONFLICT);
    }

    @Test
    void get_list_andPending_returnMappedAssessments() {
        RiskAssessment a1 = savedAssessment("TXN-1", 10);
        RiskAssessment a2 = savedAssessment("TXN-2", 85);
        when(repository.findById("TXN-2")).thenReturn(Optional.of(a2));
        when(repository.findAll()).thenReturn(List.of(a1, a2));
        when(repository.findByReviewStatus(ReviewStatus.AWAITING_REVIEW)).thenReturn(List.of(a2));

        assertThat(service.get("TXN-2").level()).isEqualTo(RiskLevel.HIGH);
        assertThat(service.list()).hasSize(2);
        assertThat(service.pending()).hasSize(1)
                .extracting(Assessment::transactionId)
                .containsExactly("TXN-2");
    }

    @Test
    void get_throwsNotFoundWhenMissing() {
        when(repository.findById("TXN-404")).thenReturn(Optional.empty());

        assertStatus(() -> service.get("TXN-404"), HttpStatus.NOT_FOUND);
    }

    @Test
    void review_approvesModerateByClientAndRejectsAnalyst() {
        RiskAssessment moderate = savedAssessment("TXN-1", 40);
        when(repository.findById("TXN-1")).thenReturn(Optional.of(moderate));

        assertStatus(() -> service.review("TXN-1", new Review(true, "Analyste"), false), HttpStatus.CONFLICT);

        Assessment approved = service.review("TXN-1", new Review(true, "Client OK"), true);
        assertThat(approved.reviewStatus()).isEqualTo(ReviewStatus.APPROVED);
        assertThat(approved.reviewReason()).isEqualTo("Client OK");
    }

    @Test
    void review_throwsNotFoundWhenAssessmentMissing() {
        when(repository.findById("TXN-404")).thenReturn(Optional.empty());

        assertStatus(() -> service.review("TXN-404", new Review(true, "ok"), false), HttpStatus.NOT_FOUND);
    }
}
