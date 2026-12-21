package com.krachelfahd.transaction.domain;

import com.krachelfahd.transaction.model.*;
import org.axonframework.modelling.command.TargetAggregateIdentifier;
import java.math.BigDecimal;
import java.time.Instant;

public final class TransactionMessages {
    private TransactionMessages() {}
    public record Create(@TargetAggregateIdentifier String id, TransactionType type, String accountId,
                         String destinationAccountId, String beneficiary, BigDecimal amount,
                         Currency currency, BigDecimal fees, String reference, Instant at) {}
    public record Complete(@TargetAggregateIdentifier String id, Instant at) {}
    public record Fail(@TargetAggregateIdentifier String id, String reason, Instant at) {}
    public record Cancel(@TargetAggregateIdentifier String id, String reason, Instant at) {}
    public record Reverse(@TargetAggregateIdentifier String id, String reason, Instant at) {}
    public record Created(String id, TransactionType type, String accountId, String destinationAccountId,
                          String beneficiary, BigDecimal amount, Currency currency, BigDecimal fees,
                          String reference, Instant at) {}
    public record Completed(String id, Instant at) {}
    public record Failed(String id, String reason, Instant at) {}
    public record Cancelled(String id, String reason, Instant at) {}
    public record Reversed(String id, String reason, Instant at) {}
}
