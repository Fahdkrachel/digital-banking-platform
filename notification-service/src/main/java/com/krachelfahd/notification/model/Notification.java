package com.krachelfahd.notification.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="notifications")
public class Notification {
    @Id private String id;
    private String accountId;
    private String recipient;
    private String subject;
    @Column(length=4000) private String body;
    @Enumerated(EnumType.STRING) private NotificationStatus status;
    private int attempts;
    private Instant createdAt;
    private Instant sentAt;
    @Column(length=1000) private String lastError;
    protected Notification() {}
    public Notification(String id,String accountId,String recipient,String subject,String body) {
        this.id=id; this.accountId=accountId; this.recipient=recipient; this.subject=subject; this.body=body;
        this.status=NotificationStatus.PENDING; this.createdAt=Instant.now();
    }
    public void sent(String recipient) {
        this.recipient=recipient; status=NotificationStatus.SENT; attempts++; sentAt=Instant.now(); lastError=null;
    }
    public void failed() {
        attempts++; lastError="Envoi indisponible";
        if (attempts>=5) status=NotificationStatus.FAILED;
    }
    public void retry() { if (status==NotificationStatus.FAILED) { status=NotificationStatus.PENDING; attempts=0; lastError=null; } }
    public String getId() { return id; }
    public String getAccountId() { return accountId; }
    public String getRecipient() { return recipient; }
    public String getSubject() { return subject; }
    public String getBody() { return body; }
    public NotificationStatus getStatus() { return status; }
    public int getAttempts() { return attempts; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getSentAt() { return sentAt; }
    public String getLastError() { return lastError; }
}
