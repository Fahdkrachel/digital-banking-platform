package com.krachelfahd.transaction.scheduler;

import com.krachelfahd.transaction.domain.TransactionMessages.Created;
import com.krachelfahd.transaction.model.*;
import com.krachelfahd.transaction.repository.TransactionViewRepository;
import com.krachelfahd.transaction.service.TransactionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionTimeoutSchedulerTest {

    @Mock
    private TransactionViewRepository views;

    @Mock
    private TransactionService service;

    @InjectMocks
    private TransactionTimeoutScheduler scheduler;

    private TransactionView pendingView(String id) {
        return new TransactionView(new Created(
                id, TransactionType.NATIONAL_TRANSFER, "ACC-1", null, "Karim",
                new BigDecimal("100.00"), Currency.MAD, new BigDecimal("3.00"),
                "REF-" + id, Instant.parse("2025-01-01T00:00:00Z")
        ));
    }

    @Test
    void expire_failsAllExpiredPendingTransactions() {
        when(views.findByStatusAndCreatedAtBefore(eq(TransactionStatus.PENDING), any(Instant.class)))
                .thenReturn(List.of(pendingView("TXN-1"), pendingView("TXN-2")));

        scheduler.expire();

        verify(service).fail("TXN-1", "TIMEOUT");
        verify(service).fail("TXN-2", "TIMEOUT");
    }

    @Test
    void expire_continuesWhenOneTransactionThrowsRuntimeException() {
        when(views.findByStatusAndCreatedAtBefore(eq(TransactionStatus.PENDING), any(Instant.class)))
                .thenReturn(List.of(pendingView("TXN-1"), pendingView("TXN-2")));
        doThrow(new IllegalStateException("Already completed")).when(service).fail("TXN-1", "TIMEOUT");

        scheduler.expire();

        verify(service).fail("TXN-1", "TIMEOUT");
        verify(service).fail("TXN-2", "TIMEOUT");
    }

    @Test
    void expire_doesNothingWhenNoExpiredTransactionsFound() {
        when(views.findByStatusAndCreatedAtBefore(eq(TransactionStatus.PENDING), any(Instant.class)))
                .thenReturn(List.of());

        scheduler.expire();

        verifyNoInteractions(service);
    }
}
