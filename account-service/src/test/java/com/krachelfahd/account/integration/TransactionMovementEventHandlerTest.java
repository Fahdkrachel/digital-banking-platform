package com.krachelfahd.account.integration;

import com.krachelfahd.account.model.AccountMovement.State;
import com.krachelfahd.account.service.MovementService;
import com.krachelfahd.transaction.domain.TransactionMessages.Cancelled;
import com.krachelfahd.transaction.domain.TransactionMessages.Completed;
import com.krachelfahd.transaction.domain.TransactionMessages.Failed;
import com.krachelfahd.transaction.domain.TransactionMessages.Reversed;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class TransactionMovementEventHandlerTest {
    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Mock
    private MovementService movements;

    @InjectMocks
    private TransactionMovementEventHandler handler;

    @Test
    void completedEventTransitionsMovement() {
        handler.on(new Completed("TXN-1", NOW));
        verify(movements).transition("TXN-1", State.COMPLETED);
    }

    @Test
    void failedEventTransitionsMovement() {
        handler.on(new Failed("TXN-1", "TIMEOUT", NOW));
        verify(movements).transition("TXN-1", State.FAILED);
    }

    @Test
    void cancelledEventTransitionsMovement() {
        handler.on(new Cancelled("TXN-1", "USER", NOW));
        verify(movements).transition("TXN-1", State.CANCELLED);
    }

    @Test
    void reversedEventTransitionsMovement() {
        handler.on(new Reversed("TXN-1", "DISPUTE", NOW));
        verify(movements).transition("TXN-1", State.REVERSED);
    }
}
