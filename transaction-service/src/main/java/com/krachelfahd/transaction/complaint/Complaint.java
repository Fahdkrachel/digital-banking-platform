package com.krachelfahd.transaction.complaint;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="complaints")
public class Complaint {
    @Id private String id;
    @Column(nullable=false,unique=true) private String transactionId;
    @Column(nullable=false) private String accountId;
    @Column(nullable=false,length=2000) private String description;
    @Enumerated(EnumType.STRING) private ComplaintStatus status;
    private Instant createdAt;
    private Instant acknowledgmentDueAt;
    private Instant decisionDueAt;
    private Instant reviewedAt;
    private String decisionReason;
    private String reviewer;
    @Version private Long version;
    protected Complaint() {}
    public Complaint(String id,String transactionId,String accountId,String description,Instant now,
                     Instant acknowledgmentDueAt,Instant decisionDueAt) {
        this.id=id; this.transactionId=transactionId; this.accountId=accountId; this.description=description;
        this.createdAt=now; this.acknowledgmentDueAt=acknowledgmentDueAt; this.decisionDueAt=decisionDueAt;
        status=ComplaintStatus.OPEN;
    }
    public void startReview() {
        if (status!=ComplaintStatus.OPEN) throw new IllegalStateException("Dossier déjà pris en charge");
        status=ComplaintStatus.IN_REVIEW;
    }
    public void decide(boolean accepted,String reason,String reviewer,Instant at) {
        if (status!=ComplaintStatus.IN_REVIEW) throw new IllegalStateException("Examen préalable requis");
        status=accepted ? ComplaintStatus.ACCEPTED : ComplaintStatus.REJECTED;
        decisionReason=reason; this.reviewer=reviewer; reviewedAt=at;
    }
    public String getId() { return id; }
    public String getTransactionId() { return transactionId; }
    public String getAccountId() { return accountId; }
    public String getDescription() { return description; }
    public ComplaintStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getAcknowledgmentDueAt() { return acknowledgmentDueAt; }
    public Instant getDecisionDueAt() { return decisionDueAt; }
    public Instant getReviewedAt() { return reviewedAt; }
    public String getDecisionReason() { return decisionReason; }
    public String getReviewer() { return reviewer; }
}
