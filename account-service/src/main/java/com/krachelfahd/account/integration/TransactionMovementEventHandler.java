package com.krachelfahd.account.integration;

import com.krachelfahd.account.model.AccountMovement.State;
import com.krachelfahd.account.service.MovementService;
import com.krachelfahd.transaction.domain.TransactionMessages.Cancelled;
import com.krachelfahd.transaction.domain.TransactionMessages.Completed;
import com.krachelfahd.transaction.domain.TransactionMessages.Failed;
import com.krachelfahd.transaction.domain.TransactionMessages.Reversed;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

@Component
@ProcessingGroup("account-movements")
public class TransactionMovementEventHandler {
    private final MovementService movements;

    public TransactionMovementEventHandler(MovementService movements) {
        this.movements = movements;
    }

    @EventHandler
    public void on(Completed event) {
        movements.transition(event.id(), State.COMPLETED);
    }

    @EventHandler
    public void on(Failed event) {
        movements.transition(event.id(), State.FAILED);
    }

    @EventHandler
    public void on(Cancelled event) {
        movements.transition(event.id(), State.CANCELLED);
    }

    @EventHandler
    public void on(Reversed event) {
        movements.transition(event.id(), State.REVERSED);
    }
}
