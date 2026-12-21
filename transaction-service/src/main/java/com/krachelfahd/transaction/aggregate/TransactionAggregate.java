package com.krachelfahd.transaction.aggregate;

import com.krachelfahd.transaction.domain.TransactionMessages.*;
import com.krachelfahd.transaction.model.TransactionStatus;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.spring.stereotype.Aggregate;
import java.time.Duration;

import static org.axonframework.modelling.command.AggregateLifecycle.apply;

@Aggregate
public class TransactionAggregate {
    @AggregateIdentifier private String id;
    private TransactionStatus status;
    private java.time.Instant completedAt;
    protected TransactionAggregate() {}

    @CommandHandler
    public TransactionAggregate(Create c) {
        if (c.amount().signum() <= 0 || c.fees().signum() < 0)
            throw new IllegalArgumentException("Montant ou frais invalides");
        apply(new Created(c.id(), c.type(), c.accountId(), c.destinationAccountId(), c.beneficiary(),
                c.amount(), c.currency(), c.fees(), c.reference(), c.at()));
    }
    @CommandHandler public void complete(Complete c) {
        require(TransactionStatus.PENDING);
        apply(new Completed(id, c.at()));
    }
    @CommandHandler public void fail(Fail c) {
        require(TransactionStatus.PENDING);
        apply(new Failed(id, c.reason(), c.at()));
    }
    @CommandHandler public void cancel(Cancel c) {
        require(TransactionStatus.PENDING);
        apply(new Cancelled(id, c.reason(), c.at()));
    }
    @CommandHandler public void reverse(Reverse c) {
        require(TransactionStatus.COMPLETED);
        if (c.at().isAfter(completedAt.plus(Duration.ofDays(30))))
            throw new IllegalStateException("Délai d'inversion dépassé");
        apply(new Reversed(id, c.reason(), c.at()));
    }
    private void require(TransactionStatus expected) {
        if (status != expected) throw new IllegalStateException("Transition interdite depuis " + status);
    }
    @EventSourcingHandler public void on(Created e) { id = e.id(); status = TransactionStatus.PENDING; }
    @EventSourcingHandler public void on(Completed e) { status = TransactionStatus.COMPLETED; completedAt = e.at(); }
    @EventSourcingHandler public void on(Failed e) { status = TransactionStatus.FAILED; }
    @EventSourcingHandler public void on(Cancelled e) { status = TransactionStatus.CANCELLED; }
    @EventSourcingHandler public void on(Reversed e) { status = TransactionStatus.REVERSED; }
}
