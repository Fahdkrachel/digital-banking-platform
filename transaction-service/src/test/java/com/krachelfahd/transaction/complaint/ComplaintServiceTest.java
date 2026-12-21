package com.krachelfahd.transaction.complaint;

import com.krachelfahd.transaction.complaint.ComplaintDtos.Decision;
import com.krachelfahd.transaction.complaint.ComplaintDtos.Open;
import com.krachelfahd.transaction.complaint.ComplaintDtos.View;
import com.krachelfahd.transaction.domain.ComplaintMessages;
import com.krachelfahd.transaction.dto.TransactionDtos;
import com.krachelfahd.transaction.model.Currency;
import com.krachelfahd.transaction.model.TransactionStatus;
import com.krachelfahd.transaction.model.TransactionType;
import com.krachelfahd.transaction.service.TransactionService;
import org.axonframework.eventhandling.gateway.EventGateway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ComplaintServiceTest {

    @Mock
    private ComplaintRepository complaints;

    @Mock
    private TransactionService transactions;

    @Mock
    private EventGateway events;

    @Mock
    private BusinessCalendar calendar;

    @InjectMocks
    private ComplaintService service;

    private TransactionDtos.View transactionView(TransactionStatus status, Instant updatedAt) {
        return new TransactionDtos.View(
                "TXN-1", TransactionType.NATIONAL_TRANSFER, "ACC-1", null, "Salma",
                new BigDecimal("500.00"), Currency.MAD, new BigDecimal("3.00"),
                "REF-1", status, null, Instant.now().minus(Duration.ofDays(5)), updatedAt
        );
    }

    private Complaint complaint(ComplaintStatus status) {
        Instant now = Instant.now();
        Complaint c = new Complaint("REC-1", "TXN-1", "ACC-1", "Doublon",
                now, now.plus(Duration.ofDays(2)), now.plus(Duration.ofDays(15)));
        if (status == ComplaintStatus.IN_REVIEW) {
            c.startReview();
        } else if (status == ComplaintStatus.ACCEPTED) {
            c.startReview();
            c.decide(true, "Acceptée", "analyste-1", now);
        } else if (status == ComplaintStatus.REJECTED) {
            c.startReview();
            c.decide(false, "Refusée", "analyste-1", now);
        }
        return c;
    }

    private void assertStatus(Runnable action, HttpStatus expectedStatus) {
        assertThatThrownBy(action::run)
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(expectedStatus);
    }

    @Test
    void open_createsComplaintAndPublishesOpenedEvent() {
        Instant ack = Instant.now().plus(Duration.ofDays(2));
        Instant dec = Instant.now().plus(Duration.ofDays(15));
        when(transactions.get("TXN-1")).thenReturn(transactionView(TransactionStatus.COMPLETED, Instant.now()));
        when(complaints.existsByTransactionId("TXN-1")).thenReturn(false);
        when(calendar.addDays(any(Instant.class), eq(2))).thenReturn(ack);
        when(calendar.addDays(any(Instant.class), eq(15))).thenReturn(dec);
        when(complaints.save(any(Complaint.class))).thenAnswer(inv -> inv.getArgument(0));

        View view = service.open(new Open("TXN-1", "Débit en double"));

        assertThat(view.id()).startsWith("REC-");
        assertThat(view.transactionId()).isEqualTo("TXN-1");
        assertThat(view.accountId()).isEqualTo("ACC-1");
        assertThat(view.status()).isEqualTo(ComplaintStatus.OPEN);
        assertThat(view.acknowledgmentDueAt()).isEqualTo(ack);
        assertThat(view.decisionDueAt()).isEqualTo(dec);

        ArgumentCaptor<ComplaintMessages.Opened> eventCaptor = ArgumentCaptor.forClass(ComplaintMessages.Opened.class);
        verify(events).publish(eventCaptor.capture());
        assertThat(eventCaptor.getValue().complaintId()).isEqualTo(view.id());
        assertThat(eventCaptor.getValue().transactionId()).isEqualTo("TXN-1");
        assertThat(eventCaptor.getValue().accountId()).isEqualTo("ACC-1");
    }

    @Test
    void open_throwsConflictWhenComplaintAlreadyExistsForTransaction() {
        when(transactions.get("TXN-1")).thenReturn(transactionView(TransactionStatus.COMPLETED, Instant.now()));
        when(complaints.existsByTransactionId("TXN-1")).thenReturn(true);

        assertStatus(() -> service.open(new Open("TXN-1", "Doublon")), HttpStatus.CONFLICT);
        verify(complaints, never()).save(any());
        verifyNoInteractions(events);
    }

    @Test
    void review_transitionsOpenToInReview() {
        Complaint c = complaint(ComplaintStatus.OPEN);
        when(complaints.findForUpdate("REC-1")).thenReturn(Optional.of(c));

        View view = service.review("REC-1");

        assertThat(view.status()).isEqualTo(ComplaintStatus.IN_REVIEW);
    }

    @Test
    void review_throwsConflictWhenStatusTransitionForbidden() {
        Complaint c = complaint(ComplaintStatus.IN_REVIEW);
        when(complaints.findForUpdate("REC-1")).thenReturn(Optional.of(c));

        assertStatus(() -> service.review("REC-1"), HttpStatus.CONFLICT);
    }

    @Test
    void review_throwsNotFoundWhenComplaintMissing() {
        when(complaints.findForUpdate("REC-404")).thenReturn(Optional.empty());

        assertStatus(() -> service.review("REC-404"), HttpStatus.NOT_FOUND);
    }

    @Test
    void decide_acceptsInReviewComplaintWithin30DaysAndReversesTransaction() {
        Complaint c = complaint(ComplaintStatus.IN_REVIEW);
        when(complaints.findForUpdate("REC-1")).thenReturn(Optional.of(c));
        when(transactions.get("TXN-1")).thenReturn(
                transactionView(TransactionStatus.COMPLETED, Instant.now().minus(Duration.ofDays(10)))
        );

        View view = service.decide("REC-1", new Decision("Doublon avéré", "analyste-1"), true);

        assertThat(view.status()).isEqualTo(ComplaintStatus.ACCEPTED);
        assertThat(view.decisionReason()).isEqualTo("Doublon avéré");
        assertThat(view.reviewer()).isEqualTo("analyste-1");
        verify(transactions).reverse("TXN-1", "Doublon avéré");

        ArgumentCaptor<ComplaintMessages.Decided> eventCaptor = ArgumentCaptor.forClass(ComplaintMessages.Decided.class);
        verify(events).publish(eventCaptor.capture());
        assertThat(eventCaptor.getValue().accepted()).isTrue();
    }

    @Test
    void decide_rejectsInReviewComplaintWithoutReversingTransaction() {
        Complaint c = complaint(ComplaintStatus.IN_REVIEW);
        when(complaints.findForUpdate("REC-1")).thenReturn(Optional.of(c));

        View view = service.decide("REC-1", new Decision("Opération valide", "analyste-1"), false);

        assertThat(view.status()).isEqualTo(ComplaintStatus.REJECTED);
        verify(transactions, never()).reverse(any(), any());

        ArgumentCaptor<ComplaintMessages.Decided> eventCaptor = ArgumentCaptor.forClass(ComplaintMessages.Decided.class);
        verify(events).publish(eventCaptor.capture());
        assertThat(eventCaptor.getValue().accepted()).isFalse();
    }

    @Test
    void decide_throwsNotFoundWhenComplaintMissing() {
        when(complaints.findForUpdate("REC-404")).thenReturn(Optional.empty());

        assertStatus(() -> service.decide("REC-404", new Decision("Raison", "analyste-1"), true), HttpStatus.NOT_FOUND);
    }

    @Test
    void decide_throwsConflictWhenStatusIsNotInReview() {
        Complaint open = complaint(ComplaintStatus.OPEN);
        Complaint accepted = complaint(ComplaintStatus.ACCEPTED);
        when(complaints.findForUpdate("REC-OPEN")).thenReturn(Optional.of(open));
        when(complaints.findForUpdate("REC-ACC")).thenReturn(Optional.of(accepted));

        assertStatus(() -> service.decide("REC-OPEN", new Decision("Raison", "analyste-1"), true), HttpStatus.CONFLICT);
        assertStatus(() -> service.decide("REC-ACC", new Decision("Raison", "analyste-1"), false), HttpStatus.CONFLICT);
        verifyNoInteractions(transactions, events);
    }

    @Test
    void decide_acceptThrowsConflictWhen30DayDeadlineExceeded() {
        Complaint c = complaint(ComplaintStatus.IN_REVIEW);
        when(complaints.findForUpdate("REC-1")).thenReturn(Optional.of(c));
        when(transactions.get("TXN-1")).thenReturn(
                transactionView(TransactionStatus.COMPLETED, Instant.now().minus(Duration.ofDays(31)))
        );

        assertStatus(() -> service.decide("REC-1", new Decision("Hors délai", "analyste-1"), true), HttpStatus.CONFLICT);
        assertThat(c.getStatus()).isEqualTo(ComplaintStatus.IN_REVIEW);
        verify(transactions, never()).reverse(any(), any());
        verifyNoInteractions(events);
    }

    @Test
    void decide_acceptThrowsConflictWhenTransactionNotCompleted() {
        Complaint c = complaint(ComplaintStatus.IN_REVIEW);
        when(complaints.findForUpdate("REC-1")).thenReturn(Optional.of(c));
        when(transactions.get("TXN-1")).thenReturn(transactionView(TransactionStatus.PENDING, Instant.now()));

        assertStatus(() -> service.decide("REC-1", new Decision("Non terminée", "analyste-1"), true), HttpStatus.CONFLICT);
        verify(transactions, never()).reverse(any(), any());
    }

    @Test
    void get_andList_returnMappedViewsAndThrowNotFoundWhenMissing() {
        Complaint c = complaint(ComplaintStatus.OPEN);
        when(complaints.findById("REC-1")).thenReturn(Optional.of(c));
        when(complaints.findById("REC-404")).thenReturn(Optional.empty());
        when(complaints.findAll()).thenReturn(List.of(c));

        assertThat(service.get("REC-1").id()).isEqualTo("REC-1");
        assertThat(service.list()).hasSize(1);
        assertStatus(() -> service.get("REC-404"), HttpStatus.NOT_FOUND);
        verify(calendar, never()).addDays(any(), anyInt());
    }
}
