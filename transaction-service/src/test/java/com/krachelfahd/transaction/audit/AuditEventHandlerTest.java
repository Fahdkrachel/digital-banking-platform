package com.krachelfahd.transaction.audit;

import com.krachelfahd.transaction.domain.TransactionMessages.*;
import com.krachelfahd.transaction.model.Currency;
import com.krachelfahd.transaction.model.TransactionType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuditEventHandlerTest {

    private static final Instant T0 = Instant.parse("2026-01-15T10:00:00Z");

    @Mock
    private AuditRepository repository;

    @InjectMocks
    private AuditEventHandler handler;

    @Test
    void onCreated_recordsPendingTransitionWithActor() {
        when(repository.existsById("TXN-1:PENDING")).thenReturn(false);

        handler.on(new Created("TXN-1", TransactionType.NATIONAL_TRANSFER, "ACC-1", null, "Salma",
                new BigDecimal("100.00"), Currency.MAD, new BigDecimal("3.00"), "REF-1", T0), "client-1");

        ArgumentCaptor<AuditEntry> captor = ArgumentCaptor.forClass(AuditEntry.class);
        verify(repository).save(captor.capture());
        AuditEntry entry = captor.getValue();
        assertThat(entry.getId()).isEqualTo("TXN-1:PENDING");
        assertThat(entry.getTransactionId()).isEqualTo("TXN-1");
        assertThat(entry.getPreviousStatus()).isNull();
        assertThat(entry.getNewStatus()).isEqualTo("PENDING");
        assertThat(entry.getReason()).isNull();
        assertThat(entry.getActor()).isEqualTo("client-1");
        assertThat(entry.getOccurredAt()).isEqualTo(T0);
    }

    @Test
    void onCompleted_failed_cancelled_andReversed_recordExpectedTransitions() {
        when(repository.existsById(anyString())).thenReturn(false);

        handler.on(new Completed("TXN-1", T0.plusSeconds(10)), "system");
        handler.on(new Failed("TXN-2", "TIMEOUT", T0.plusSeconds(20)), "scheduler");
        handler.on(new Cancelled("TXN-3", "USER", T0.plusSeconds(30)), "client-3");
        handler.on(new Reversed("TXN-1", "DISPUTE", T0.plusSeconds(40)), "analyste-1");

        ArgumentCaptor<AuditEntry> captor = ArgumentCaptor.forClass(AuditEntry.class);
        verify(repository, times(4)).save(captor.capture());

        assertThat(captor.getAllValues()).extracting(
                AuditEntry::getId,
                AuditEntry::getPreviousStatus,
                AuditEntry::getNewStatus,
                AuditEntry::getReason,
                AuditEntry::getActor
        ).containsExactly(
                org.assertj.core.groups.Tuple.tuple("TXN-1:COMPLETED", "PENDING", "COMPLETED", null, "system"),
                org.assertj.core.groups.Tuple.tuple("TXN-2:FAILED", "PENDING", "FAILED", "TIMEOUT", "scheduler"),
                org.assertj.core.groups.Tuple.tuple("TXN-3:CANCELLED", "PENDING", "CANCELLED", "USER", "client-3"),
                org.assertj.core.groups.Tuple.tuple("TXN-1:REVERSED", "COMPLETED", "REVERSED", "DISPUTE", "analyste-1")
        );
    }

    @Test
    void onEvent_usesNonRenseigneWhenActorMissing() {
        when(repository.existsById("TXN-1:COMPLETED")).thenReturn(false);

        handler.on(new Completed("TXN-1", T0), null);

        ArgumentCaptor<AuditEntry> captor = ArgumentCaptor.forClass(AuditEntry.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getActor()).isEqualTo("NON_RENSEIGNE");
    }

    @Test
    void onEvent_doesNotCreateDuplicateWhenSameEventReceivedTwice() {
        when(repository.existsById("TXN-1:FAILED")).thenReturn(false, true);

        Failed event = new Failed("TXN-1", "TIMEOUT", T0);
        handler.on(event, "scheduler");
        handler.on(event, "scheduler");

        verify(repository, times(1)).save(any(AuditEntry.class));
    }
}
