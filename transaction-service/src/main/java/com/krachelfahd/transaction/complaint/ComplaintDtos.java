package com.krachelfahd.transaction.complaint;

import jakarta.validation.constraints.*;
import java.time.Instant;

public final class ComplaintDtos {
    private ComplaintDtos() {}
    public record Open(@NotBlank String transactionId,@NotBlank @Size(max=2000) String description) {}
    public record Decision(@NotBlank String reason,@NotBlank String reviewer) {}
    public record View(String id,String transactionId,String accountId,String description,ComplaintStatus status,
                       Instant createdAt,Instant acknowledgmentDueAt,Instant decisionDueAt,Instant reviewedAt,
                       String decisionReason,String reviewer) {}
    public static View from(Complaint c) {
        return new View(c.getId(),c.getTransactionId(),c.getAccountId(),c.getDescription(),c.getStatus(),
                c.getCreatedAt(),c.getAcknowledgmentDueAt(),c.getDecisionDueAt(),c.getReviewedAt(),
                c.getDecisionReason(),c.getReviewer());
    }
}
