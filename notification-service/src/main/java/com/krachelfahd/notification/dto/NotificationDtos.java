package com.krachelfahd.notification.dto;

import com.krachelfahd.notification.model.*;
import jakarta.validation.constraints.*;
import java.time.Instant;

public final class NotificationDtos {
    private NotificationDtos() {}
    public record Send(@NotBlank @Email String recipient,@NotBlank @Size(max=255) String subject,
                       @NotBlank @Size(max=4000) String body) {}
    public record Response(String id,String recipient,String subject,String body,NotificationStatus status,
                           int attempts,Instant createdAt,Instant sentAt,String lastError) {}
    public static Response from(Notification n) {
        return new Response(n.getId(),n.getRecipient(),n.getSubject(),n.getBody(),n.getStatus(),
                n.getAttempts(),n.getCreatedAt(),n.getSentAt(),n.getLastError());
    }
}
