package com.krachelfahd.transaction.audit;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="transaction_audit_entries")
public class AuditEntry {
    @Id private String id;
    @Column(nullable=false) private String transactionId;
    private String previousStatus;
    private String newStatus;
    private String reason;
    private String actor;
    private Instant occurredAt;
    protected AuditEntry() {}
    public AuditEntry(String transactionId,String previousStatus,String newStatus,String reason,String actor,Instant at) {
        this.id=transactionId+":"+newStatus; this.transactionId=transactionId;
        this.previousStatus=previousStatus; this.newStatus=newStatus; this.reason=reason; this.actor=actor; this.occurredAt=at;
    }
    public String getId() { return id; }
    public String getTransactionId() { return transactionId; }
    public String getPreviousStatus() { return previousStatus; }
    public String getNewStatus() { return newStatus; }
    public String getReason() { return reason; }
    public String getActor() { return actor; }
    public Instant getOccurredAt() { return occurredAt; }
}
