package com.krachelfahd.transaction.aggregate;

import com.krachelfahd.transaction.domain.TransactionMessages.*;
import com.krachelfahd.transaction.model.Currency;
import com.krachelfahd.transaction.model.TransactionType;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mockStatic;

class TransactionAggregateTest {

    private static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");

    private Create createCommand(BigDecimal amount, BigDecimal fees) {
        return new Create(
                "TXN-1", TransactionType.NATIONAL_TRANSFER, "ACC-1", null,
                "Karim", amount, Currency.MAD, fees, "REF-1", T0
        );
    }

    private TransactionAggregate pendingAggregate() {
        TransactionAggregate aggregate = new TransactionAggregate();
        aggregate.on(new Created(
                "TXN-1", TransactionType.NATIONAL_TRANSFER, "ACC-1", null,
                "Karim", new BigDecimal("100.00"), Currency.MAD, new BigDecimal("3.00"), "REF-1", T0
        ));
        return aggregate;
    }

    @Test
    void create_appliesCreatedEventWhenValid() {
        try (MockedStatic<AggregateLifecycle> lifecycle = mockStatic(AggregateLifecycle.class)) {
            Create cmd = createCommand(new BigDecimal("100.00"), new BigDecimal("3.00"));

            new TransactionAggregate(cmd);

            lifecycle.verify(() -> AggregateLifecycle.apply(new Created(
                    "TXN-1", TransactionType.NATIONAL_TRANSFER, "ACC-1", null,
                    "Karim", new BigDecimal("100.00"), Currency.MAD, new BigDecimal("3.00"), "REF-1", T0
            )));
        }
    }

    @Test
    void create_rejectsNonPositiveAmountOrNegativeFees() {
        try (MockedStatic<AggregateLifecycle> lifecycle = mockStatic(AggregateLifecycle.class)) {
            assertThatThrownBy(() -> new TransactionAggregate(createCommand(BigDecimal.ZERO, BigDecimal.ZERO)))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new TransactionAggregate(createCommand(new BigDecimal("-5.00"), BigDecimal.ZERO)))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new TransactionAggregate(createCommand(new BigDecimal("10.00"), new BigDecimal("-1.00"))))
                    .isInstanceOf(IllegalArgumentException.class);
            lifecycle.verifyNoInteractions();
        }
    }

    @Test
    void complete_fromPendingAppliesCompletedEvent() {
        TransactionAggregate aggregate = pendingAggregate();
        Instant at = T0.plus(Duration.ofMinutes(5));

        try (MockedStatic<AggregateLifecycle> lifecycle = mockStatic(AggregateLifecycle.class)) {
            aggregate.complete(new Complete("TXN-1", at));

            lifecycle.verify(() -> AggregateLifecycle.apply(new Completed("TXN-1", at)));
        }
    }

    @Test
    void fail_fromPendingAppliesFailedEvent() {
        TransactionAggregate aggregate = pendingAggregate();
        Instant at = T0.plus(Duration.ofHours(72));

        try (MockedStatic<AggregateLifecycle> lifecycle = mockStatic(AggregateLifecycle.class)) {
            aggregate.fail(new Fail("TXN-1", "TIMEOUT", at));

            lifecycle.verify(() -> AggregateLifecycle.apply(new Failed("TXN-1", "TIMEOUT", at)));
        }
    }

    @Test
    void cancel_fromPendingAppliesCancelledEvent() {
        TransactionAggregate aggregate = pendingAggregate();
        Instant at = T0.plus(Duration.ofMinutes(1));

        try (MockedStatic<AggregateLifecycle> lifecycle = mockStatic(AggregateLifecycle.class)) {
            aggregate.cancel(new Cancel("TXN-1", "USER_REQUEST", at));

            lifecycle.verify(() -> AggregateLifecycle.apply(new Cancelled("TXN-1", "USER_REQUEST", at)));
        }
    }

    @Test
    void reverse_fromCompletedWithin30DaysAppliesReversedEvent() {
        TransactionAggregate aggregate = pendingAggregate();
        Instant completedAt = T0.plus(Duration.ofMinutes(5));
        aggregate.on(new Completed("TXN-1", completedAt));
        Instant reverseAt = completedAt.plus(Duration.ofDays(30));

        try (MockedStatic<AggregateLifecycle> lifecycle = mockStatic(AggregateLifecycle.class)) {
            aggregate.reverse(new Reverse("TXN-1", "DISPUTE", reverseAt));

            lifecycle.verify(() -> AggregateLifecycle.apply(new Reversed("TXN-1", "DISPUTE", reverseAt)));
        }
    }

    @Test
    void reverse_after30DaysThrowsIllegalStateException() {
        TransactionAggregate aggregate = pendingAggregate();
        Instant completedAt = T0.plus(Duration.ofMinutes(5));
        aggregate.on(new Completed("TXN-1", completedAt));
        Instant tooLate = completedAt.plus(Duration.ofDays(30)).plusSeconds(1);

        try (MockedStatic<AggregateLifecycle> lifecycle = mockStatic(AggregateLifecycle.class)) {
            assertThatThrownBy(() -> aggregate.reverse(new Reverse("TXN-1", "DISPUTE", tooLate)))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("inversion");
            lifecycle.verifyNoInteractions();
        }
    }

    @Test
    void invalidTransitions_throwIllegalStateException() {
        TransactionAggregate pending = pendingAggregate();
        TransactionAggregate completed = pendingAggregate();
        completed.on(new Completed("TXN-1", T0));
        TransactionAggregate failed = pendingAggregate();
        failed.on(new Failed("TXN-1", "ERR", T0));
        TransactionAggregate cancelled = pendingAggregate();
        cancelled.on(new Cancelled("TXN-1", "CANCEL", T0));
        TransactionAggregate reversed = pendingAggregate();
        reversed.on(new Completed("TXN-1", T0));
        reversed.on(new Reversed("TXN-1", "REV", T0));

        try (MockedStatic<AggregateLifecycle> lifecycle = mockStatic(AggregateLifecycle.class)) {
            assertThatThrownBy(() -> pending.reverse(new Reverse("TXN-1", "NO", T0)))
                    .isInstanceOf(IllegalStateException.class);
            assertThatThrownBy(() -> completed.complete(new Complete("TXN-1", T0)))
                    .isInstanceOf(IllegalStateException.class);
            assertThatThrownBy(() -> completed.fail(new Fail("TXN-1", "NO", T0)))
                    .isInstanceOf(IllegalStateException.class);
            assertThatThrownBy(() -> completed.cancel(new Cancel("TXN-1", "NO", T0)))
                    .isInstanceOf(IllegalStateException.class);
            assertThatThrownBy(() -> failed.complete(new Complete("TXN-1", T0)))
                    .isInstanceOf(IllegalStateException.class);
            assertThatThrownBy(() -> cancelled.complete(new Complete("TXN-1", T0)))
                    .isInstanceOf(IllegalStateException.class);
            assertThatThrownBy(() -> reversed.reverse(new Reverse("TXN-1", "NO", T0)))
                    .isInstanceOf(IllegalStateException.class);
            lifecycle.verifyNoInteractions();
        }
    }
}
