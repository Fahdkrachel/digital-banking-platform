package com.krachelfahd.notification.service;

import com.krachelfahd.notification.client.CustomerEmailClient;
import com.krachelfahd.notification.dto.NotificationDtos.Response;
import com.krachelfahd.notification.dto.NotificationDtos.Send;
import com.krachelfahd.notification.model.Notification;
import com.krachelfahd.notification.model.NotificationStatus;
import com.krachelfahd.notification.repository.NotificationRepository;
import com.krachelfahd.notification.sender.EmailSender;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository repository;

    @Mock
    private CustomerEmailClient customers;

    @Mock
    private EmailSender sender;

    @InjectMocks
    private NotificationService service;

    @Test
    void enqueue_savesPendingNotificationAndReturnsResponse() {
        when(repository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));

        Response response = service.enqueue(new Send("client@kbank.ma", "Bonjour", "Message"));

        assertThat(response.id()).isNotBlank();
        assertThat(response.recipient()).isEqualTo("client@kbank.ma");
        assertThat(response.subject()).isEqualTo("Bonjour");
        assertThat(response.body()).isEqualTo("Message");
        assertThat(response.status()).isEqualTo(NotificationStatus.PENDING);
    }

    @Test
    void enqueueEvent_savesOnlyWhenKeyDoesNotExist() {
        when(repository.existsById("TXN-1:COMPLETED")).thenReturn(false);
        when(repository.existsById("TXN-2:COMPLETED")).thenReturn(true);

        service.enqueueEvent("TXN-1:COMPLETED", "ACC-1", "Sujet", "Corps");
        service.enqueueEvent("TXN-2:COMPLETED", "ACC-1", "Sujet", "Corps");

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(repository, times(1)).save(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo("TXN-1:COMPLETED");
        assertThat(captor.getValue().getAccountId()).isEqualTo("ACC-1");
        assertThat(captor.getValue().getRecipient()).isNull();
    }

    @Test
    void deliver_sendsDirectlyWhenRecipientAlreadySet() {
        Notification n = new Notification("N-1", null, "direct@kbank.ma", "Sujet", "Corps");
        when(repository.findForUpdate("N-1")).thenReturn(Optional.of(n));

        service.deliver("N-1");

        verifyNoInteractions(customers);
        verify(sender).send("direct@kbank.ma", "Sujet", "Corps");
        assertThat(n.getStatus()).isEqualTo(NotificationStatus.SENT);
    }

    @Test
    void deliver_resolvesEmailFromAccountWhenRecipientNull() {
        Notification n = new Notification("N-1", "ACC-1", null, "Sujet", "Corps");
        when(repository.findForUpdate("N-1")).thenReturn(Optional.of(n));
        when(customers.email("ACC-1")).thenReturn("resolved@kbank.ma");

        service.deliver("N-1");

        verify(sender).send("resolved@kbank.ma", "Sujet", "Corps");
        assertThat(n.getRecipient()).isEqualTo("resolved@kbank.ma");
        assertThat(n.getStatus()).isEqualTo(NotificationStatus.SENT);
    }

    @Test
    void deliver_skipsWhenNotificationNotPending() {
        Notification n = new Notification("N-1", null, "direct@kbank.ma", "Sujet", "Corps");
        n.sent("direct@kbank.ma");
        when(repository.findForUpdate("N-1")).thenReturn(Optional.of(n));

        service.deliver("N-1");

        verifyNoInteractions(customers, sender);
    }

    @Test
    void deliver_recordsFailureWhenSenderThrows() {
        Notification n = new Notification("N-1", null, "direct@kbank.ma", "Sujet", "Corps");
        when(repository.findForUpdate("N-1")).thenReturn(Optional.of(n));
        doThrow(new RuntimeException("SMTP down")).when(sender).send(any(), any(), any());

        service.deliver("N-1");

        assertThat(n.getAttempts()).isEqualTo(1);
        assertThat(n.getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(n.getLastError()).isEqualTo("Envoi indisponible");
    }

    @Test
    void list_andGet_returnResponses() {
        Notification n = new Notification("N-1", "ACC-1", "a@kbank.ma", "Sujet", "Corps");
        when(repository.findAll()).thenReturn(List.of(n));
        when(repository.findById("N-1")).thenReturn(Optional.of(n));

        assertThat(service.list()).hasSize(1);
        assertThat(service.get("N-1").id()).isEqualTo("N-1");
    }

    @Test
    void get_throwsNotFoundWhenMissing() {
        when(repository.findById("N-404")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get("N-404"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void retry_resetsFailedNotificationAndThrowsNotFoundWhenMissing() {
        Notification failed = new Notification("N-1", null, "a@kbank.ma", "Sujet", "Corps");
        for (int i = 0; i < 5; i++) {
            failed.failed();
        }
        when(repository.findForUpdate("N-1")).thenReturn(Optional.of(failed));
        when(repository.findForUpdate("N-404")).thenReturn(Optional.empty());

        Response response = service.retry("N-1");
        assertThat(response.status()).isEqualTo(NotificationStatus.PENDING);
        assertThat(response.attempts()).isZero();

        assertThatThrownBy(() -> service.retry("N-404"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }
}
