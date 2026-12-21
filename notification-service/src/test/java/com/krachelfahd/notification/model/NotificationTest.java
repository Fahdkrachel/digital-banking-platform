package com.krachelfahd.notification.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationTest {

    private Notification newPending() {
        return new Notification("N-1", "ACC-1", null, "Sujet", "Corps");
    }

    @Test
    void constructor_initializesPendingState() {
        Notification n = newPending();

        assertThat(n.getId()).isEqualTo("N-1");
        assertThat(n.getAccountId()).isEqualTo("ACC-1");
        assertThat(n.getRecipient()).isNull();
        assertThat(n.getSubject()).isEqualTo("Sujet");
        assertThat(n.getBody()).isEqualTo("Corps");
        assertThat(n.getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(n.getAttempts()).isZero();
        assertThat(n.getCreatedAt()).isNotNull();
        assertThat(n.getSentAt()).isNull();
        assertThat(n.getLastError()).isNull();
    }

    @Test
    void sent_updatesRecipientStatusAttemptsSentAtAndClearsError() {
        Notification n = newPending();
        n.failed();

        n.sent("client@kbank.ma");

        assertThat(n.getRecipient()).isEqualTo("client@kbank.ma");
        assertThat(n.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(n.getAttempts()).isEqualTo(2);
        assertThat(n.getSentAt()).isNotNull();
        assertThat(n.getLastError()).isNull();
    }

    @Test
    void failed_staysPendingUntilFifthAttemptThenBecomesFailed() {
        Notification n = newPending();

        for (int i = 1; i <= 4; i++) {
            n.failed();
            assertThat(n.getAttempts()).isEqualTo(i);
            assertThat(n.getStatus()).isEqualTo(NotificationStatus.PENDING);
            assertThat(n.getLastError()).isEqualTo("Envoi indisponible");
        }

        n.failed();

        assertThat(n.getAttempts()).isEqualTo(5);
        assertThat(n.getStatus()).isEqualTo(NotificationStatus.FAILED);
    }

    @Test
    void retry_resetsOnlyWhenFailed() {
        Notification failed = newPending();
        for (int i = 0; i < 5; i++) {
            failed.failed();
        }
        failed.retry();

        assertThat(failed.getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(failed.getAttempts()).isZero();
        assertThat(failed.getLastError()).isNull();

        Notification sent = newPending();
        sent.sent("client@kbank.ma");
        sent.retry();

        assertThat(sent.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(sent.getAttempts()).isEqualTo(1);
    }
}
