package com.krachelfahd.notification.model;

import jakarta.persistence.*;

@Entity
@Table(name="notification_transaction_recipients")
public class TransactionRecipient {
    @Id private String transactionId;
    private String accountId;
    protected TransactionRecipient() {}
    public TransactionRecipient(String transactionId,String accountId) {
        this.transactionId=transactionId; this.accountId=accountId;
    }
    public String getAccountId() { return accountId; }
}
