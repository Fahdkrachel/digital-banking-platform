package com.krachelfahd.transaction.integration;

import com.krachelfahd.transaction.client.AccountClient;
import com.krachelfahd.transaction.domain.TransactionMessages.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AccountMovementHandlerTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Mock
    private AccountClient accounts;

    @InjectMocks
    private AccountMovementHandler handler;

    @Test
    void onCompleted_transitionsMovementToCompleted() {
        handler.on(new Completed("TXN-1", NOW));

        verify(accounts).transition("TXN-1", "COMPLETED");
    }

    @Test
    void onFailed_transitionsMovementToFailed() {
        handler.on(new Failed("TXN-1", "TIMEOUT", NOW));

        verify(accounts).transition("TXN-1", "FAILED");
    }

    @Test
    void onCancelled_transitionsMovementToCancelled() {
        handler.on(new Cancelled("TXN-1", "USER", NOW));

        verify(accounts).transition("TXN-1", "CANCELLED");
    }

    @Test
    void onReversed_transitionsMovementToReversed() {
        handler.on(new Reversed("TXN-1", "DISPUTE", NOW));

        verify(accounts).transition("TXN-1", "REVERSED");
    }
}
