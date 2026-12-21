package com.krachelfahd.transaction.projection;

import com.krachelfahd.transaction.domain.TransactionMessages.*;
import com.krachelfahd.transaction.model.*;
import com.krachelfahd.transaction.repository.TransactionViewRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionProjectionTest {

    private static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");
    private static final Instant T1 = Instant.parse("2026-01-01T11:00:00Z");

    @Mock
    private TransactionViewRepository repository;

    @InjectMocks
    private TransactionProjection projection;

    private Created createdEvent() {
        return new Created(
                "TXN-1", TransactionType.CASH_DEPOSIT, "ACC-1", null, null,
                new BigDecimal("100.00"), Currency.MAD, BigDecimal.ZERO, "REF-1", T0
        );
    }

    @Test
    void onCreated_savesNewViewWhenAbsent() {
        when(repository.existsById("TXN-1")).thenReturn(false);

        projection.on(createdEvent());

        ArgumentCaptor<TransactionView> captor = ArgumentCaptor.forClass(TransactionView.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().toResponse().status()).isEqualTo(TransactionStatus.PENDING);
        assertThat(captor.getValue().toResponse().id()).isEqualTo("TXN-1");
    }

    @Test
    void onCreated_isIdempotentWhenViewAlreadyExists() {
        when(repository.existsById("TXN-1")).thenReturn(true);

        projection.on(createdEvent());

        verify(repository, never()).save(any());
    }

    @Test
    void onCompleted_updatesStatusWithNullReason() {
        TransactionView view = new TransactionView(createdEvent());
        when(repository.findById("TXN-1")).thenReturn(Optional.of(view));

        projection.on(new Completed("TXN-1", T1));

        assertThat(view.toResponse().status()).isEqualTo(TransactionStatus.COMPLETED);
        assertThat(view.toResponse().reason()).isNull();
        assertThat(view.toResponse().updatedAt()).isEqualTo(T1);
        verify(repository).save(view);
    }

    @Test
    void onFailed_updatesStatusAndReason() {
        TransactionView view = new TransactionView(createdEvent());
        when(repository.findById("TXN-1")).thenReturn(Optional.of(view));

        projection.on(new Failed("TXN-1", "TIMEOUT", T1));

        assertThat(view.toResponse().status()).isEqualTo(TransactionStatus.FAILED);
        assertThat(view.toResponse().reason()).isEqualTo("TIMEOUT");
        assertThat(view.toResponse().updatedAt()).isEqualTo(T1);
        verify(repository).save(view);
    }

    @Test
    void onCancelled_updatesStatusAndReason() {
        TransactionView view = new TransactionView(createdEvent());
        when(repository.findById("TXN-1")).thenReturn(Optional.of(view));

        projection.on(new Cancelled("TXN-1", "CLIENT", T1));

        assertThat(view.toResponse().status()).isEqualTo(TransactionStatus.CANCELLED);
        assertThat(view.toResponse().reason()).isEqualTo("CLIENT");
        verify(repository).save(view);
    }

    @Test
    void onReversed_updatesStatusAndReason() {
        TransactionView view = new TransactionView(createdEvent());
        when(repository.findById("TXN-1")).thenReturn(Optional.of(view));

        projection.on(new Reversed("TXN-1", "DISPUTE", T1));

        assertThat(view.toResponse().status()).isEqualTo(TransactionStatus.REVERSED);
        assertThat(view.toResponse().reason()).isEqualTo("DISPUTE");
        verify(repository).save(view);
    }

    @Test
    void update_throwsWhenViewMissing() {
        when(repository.findById("TXN-MISSING")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projection.on(new Completed("TXN-MISSING", T1)))
                .isInstanceOf(NoSuchElementException.class);
    }
}
