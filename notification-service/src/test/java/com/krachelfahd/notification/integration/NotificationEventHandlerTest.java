package com.krachelfahd.notification.integration;

import com.krachelfahd.notification.client.TransactionAccountClient;
import com.krachelfahd.notification.model.TransactionRecipient;
import com.krachelfahd.notification.repository.TransactionRecipientRepository;
import com.krachelfahd.notification.service.NotificationService;
import com.krachelfahd.transaction.domain.ComplaintMessages;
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
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationEventHandlerTest {

    private static final Instant NOW = Instant.parse("2026-01-15T12:00:00Z");

    @Mock
    private TransactionRecipientRepository recipients;

    @Mock
    private NotificationService notifications;

    @Mock
    private TransactionAccountClient transactions;

    @InjectMocks
    private NotificationEventHandler handler;

    @Test
    void onCreated_savesRecipientOnlyIfAbsent() {
        Created event = new Created("TXN-1", TransactionType.CASH_DEPOSIT, "ACC-1", null, null,
                new BigDecimal("100.00"), Currency.MAD, BigDecimal.ZERO, "REF-1", NOW);
        when(recipients.existsById("TXN-1")).thenReturn(false, true);

        handler.on(event);
        handler.on(event);

        ArgumentCaptor<TransactionRecipient> captor = ArgumentCaptor.forClass(TransactionRecipient.class);
        verify(recipients, times(1)).save(captor.capture());
        assertThat(captor.getValue().getAccountId()).isEqualTo("ACC-1");
    }

    @Test
    void onCompleted_usesCachedRecipientWithoutCallingTransactionService() {
        when(recipients.findById("TXN-1")).thenReturn(Optional.of(new TransactionRecipient("TXN-1", "ACC-1")));

        handler.on(new Completed("TXN-1", NOW));

        verifyNoInteractions(transactions);
        verify(notifications).enqueueEvent(
                "TXN-1:COMPLETED", "ACC-1", "Transaction terminée",
                "Votre transaction a été terminée. Référence : TXN-1"
        );
    }

    @Test
    void onFailed_fallsBackToTransactionClientAndCachesRecipient() {
        when(recipients.findById("TXN-2")).thenReturn(Optional.empty());
        when(transactions.accountId("TXN-2")).thenReturn("ACC-2");

        handler.on(new Failed("TXN-2", "TIMEOUT", NOW));

        verify(recipients).save(any(TransactionRecipient.class));
        verify(notifications).enqueueEvent(
                "TXN-2:FAILED", "ACC-2", "Transaction échouée",
                "Votre transaction a échoué. Référence : TXN-2"
        );
    }

    @Test
    void onReversed_andCancelled_enqueueExpectedNotifications() {
        when(recipients.findById("TXN-3")).thenReturn(Optional.of(new TransactionRecipient("TXN-3", "ACC-3")));
        when(recipients.findById("TXN-4")).thenReturn(Optional.of(new TransactionRecipient("TXN-4", "ACC-4")));

        handler.on(new Reversed("TXN-3", "DISPUTE", NOW));
        handler.on(new Cancelled("TXN-4", "USER", NOW));

        verify(notifications).enqueueEvent(
                "TXN-3:REVERSED", "ACC-3", "Transaction inversée",
                "Votre transaction a été inversée. Référence : TXN-3"
        );
        verify(notifications).enqueueEvent(
                "TXN-4:CANCELLED", "ACC-4", "Transaction annulée",
                "Votre transaction a été annulée. Référence : TXN-4"
        );
    }

    @Test
    void onComplaintOpened_enqueuesNotification() {
        handler.on(new ComplaintMessages.Opened("REC-1", "TXN-1", "ACC-1", NOW));

        verify(notifications).enqueueEvent(
                "REC-1:OPEN", "ACC-1", "Réclamation reçue",
                "Votre réclamation a été enregistrée. Dossier : REC-1"
        );
    }

    @Test
    void onComplaintDecided_enqueuesAcceptedAndRejectedNotifications() {
        handler.on(new ComplaintMessages.Decided("REC-1", "TXN-1", "ACC-1", true, "Doublon", NOW));
        handler.on(new ComplaintMessages.Decided("REC-2", "TXN-2", "ACC-2", false, "Valide", NOW));

        verify(notifications).enqueueEvent(
                "REC-1:DECISION", "ACC-1", "Décision de réclamation",
                "Votre réclamation REC-1 a été acceptée."
        );
        verify(notifications).enqueueEvent(
                "REC-2:DECISION", "ACC-2", "Décision de réclamation",
                "Votre réclamation REC-2 a été refusée."
        );
    }
}
