package com.krachelfahd.notification.sender;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
public class EmailSender {
    private final JavaMailSender mail;
    private final String from;
    public EmailSender(JavaMailSender mail,@Value("${notification.from}") String from) {
        this.mail=mail; this.from=from;
    }
    public void send(String recipient,String subject,String body) {
        SimpleMailMessage message=new SimpleMailMessage();
        message.setFrom(from); message.setTo(recipient); message.setSubject(subject); message.setText(body);
        mail.send(message);
    }
}
