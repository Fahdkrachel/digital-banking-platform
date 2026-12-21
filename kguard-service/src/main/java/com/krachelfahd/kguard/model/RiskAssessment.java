package com.krachelfahd.kguard.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name="risk_assessments")
public class RiskAssessment {
    @Id private String transactionId;
    @Version private Long version;
    @Column(nullable=false) private String accountId;
    private String beneficiary;
    private String operationType;
    @Column(precision=19,scale=2,nullable=false) private BigDecimal amountMad;
    private int score;
    @Enumerated(EnumType.STRING) private RiskLevel level;
    @Enumerated(EnumType.STRING) private ReviewStatus reviewStatus;
    @Column(length=2000) private String signals;
    private Instant createdAt;
    private Instant reviewedAt;
    private String reviewReason;
    protected RiskAssessment() {}
    public RiskAssessment(String transactionId,String accountId,String beneficiary,String operationType,
                          BigDecimal amountMad,int score,String signals,Instant createdAt) {
        this.transactionId=transactionId; this.accountId=accountId; this.beneficiary=beneficiary;
        this.operationType=operationType; this.amountMad=amountMad; this.score=score; this.signals=signals;
        this.createdAt=createdAt;
        this.level=score<30 ? RiskLevel.LOW : score<70 ? RiskLevel.MODERATE : RiskLevel.HIGH;
        this.reviewStatus=switch(level) {
            case LOW -> ReviewStatus.NORMAL;
            case MODERATE -> ReviewStatus.AWAITING_CONFIRMATION;
            case HIGH -> ReviewStatus.AWAITING_REVIEW;
        };
    }
    public void review(boolean approved,String reason,boolean clientConfirmation) {
        if (reviewStatus!=ReviewStatus.AWAITING_REVIEW && reviewStatus!=ReviewStatus.AWAITING_CONFIRMATION)
            throw new IllegalStateException("Dossier déjà traité");
        if (reviewStatus==ReviewStatus.AWAITING_REVIEW && clientConfirmation)
            throw new IllegalStateException("Validation de l'analyste requise");
        if (reviewStatus==ReviewStatus.AWAITING_CONFIRMATION && !clientConfirmation)
            throw new IllegalStateException("Confirmation du client requise");
        reviewStatus=approved ? ReviewStatus.APPROVED : ReviewStatus.REJECTED;
        reviewedAt=Instant.now(); reviewReason=reason;
    }
    public String getTransactionId() { return transactionId; }
    public String getAccountId() { return accountId; }
    public String getBeneficiary() { return beneficiary; }
    public String getOperationType() { return operationType; }
    public BigDecimal getAmountMad() { return amountMad; }
    public int getScore() { return score; }
    public RiskLevel getLevel() { return level; }
    public ReviewStatus getReviewStatus() { return reviewStatus; }
    public String getSignals() { return signals; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getReviewedAt() { return reviewedAt; }
    public String getReviewReason() { return reviewReason; }
}
