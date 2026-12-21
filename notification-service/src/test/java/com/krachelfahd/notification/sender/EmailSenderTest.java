package com.krachelfahd.notification.sender;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class EmailSenderTest {

    @Mock
    private JavaMailSender mailSender;

    @Test
    void send_buildsAndDispatchesSimpleMailMessage() {
        EmailSender sender = new EmailSender(mailSender, "noreply@kbank.ma");

        sender.send("client@kbank.ma", "Transaction terminée", "Référence : TXN-1");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage message = captor.getValue();
        assertThat(message.getFrom()).isEqualTo("noreply@kbank.ma");
        assertThat(message.getTo()).containsExactly("client@kbank.ma");
        assertThat(message.getSubject()).isEqualTo("Transaction terminée");
        assertThat(message.getText()).isEqualTo("Référence : TXN-1");
    }
}
