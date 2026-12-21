package com.krachelfahd.transaction.model;

import com.krachelfahd.transaction.domain.TransactionMessages.Created;
import com.krachelfahd.transaction.dto.TransactionDtos.View;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class TransactionViewTest {

    @Test
    void constructor_initializesPendingViewFromCreatedEvent() {
        Instant createdAt = Instant.parse("2026-01-10T10:00:00Z");
        Created event = new Created(
                "TXN-1",
                TransactionType.NATIONAL_TRANSFER,
                "ACC-1",
                null,
                "Karim",
                new BigDecimal("250.00"),
                Currency.MAD,
                new BigDecimal("3.00"),
                "REF-1",
                createdAt
        );

        TransactionView view = new TransactionView(event);
        View response = view.toResponse();

        assertThat(response.id()).isEqualTo("TXN-1");
        assertThat(response.type()).isEqualTo(TransactionType.NATIONAL_TRANSFER);
        assertThat(response.accountId()).isEqualTo("ACC-1");
        assertThat(response.destinationAccountId()).isNull();
        assertThat(response.beneficiary()).isEqualTo("Karim");
        assertThat(response.amount()).isEqualByComparingTo("250.00");
        assertThat(response.currency()).isEqualTo(Currency.MAD);
        assertThat(response.fees()).isEqualByComparingTo("3.00");
        assertThat(response.reference()).isEqualTo("REF-1");
        assertThat(response.status()).isEqualTo(TransactionStatus.PENDING);
        assertThat(response.reason()).isNull();
        assertThat(response.createdAt()).isEqualTo(createdAt);
        assertThat(response.updatedAt()).isEqualTo(createdAt);
    }

    @Test
    void transition_updatesStatusReasonAndUpdatedAtOnly() {
        Instant createdAt = Instant.parse("2026-01-10T10:00:00Z");
        Instant updatedAt = Instant.parse("2026-01-10T12:30:00Z");
        TransactionView view = new TransactionView(new Created(
                "TXN-1", TransactionType.CASH_DEPOSIT, "ACC-1", null, null,
                new BigDecimal("100.00"), Currency.MAD, BigDecimal.ZERO, "REF-2", createdAt
        ));

        view.transition(TransactionStatus.FAILED, "TIMEOUT", updatedAt);
        View response = view.toResponse();

        assertThat(response.status()).isEqualTo(TransactionStatus.FAILED);
        assertThat(response.reason()).isEqualTo("TIMEOUT");
        assertThat(response.createdAt()).isEqualTo(createdAt);
        assertThat(response.updatedAt()).isEqualTo(updatedAt);
    }
}
