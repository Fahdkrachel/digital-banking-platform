package com.krachelfahd.transaction.domain;

import java.time.Instant;

public final class ComplaintMessages {
    private ComplaintMessages() {}
    public record Opened(String complaintId,String transactionId,String accountId,Instant at) {}
    public record Decided(String complaintId,String transactionId,String accountId,boolean accepted,
                          String reason,Instant at) {}
}
