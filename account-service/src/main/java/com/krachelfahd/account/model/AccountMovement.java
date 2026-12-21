package com.krachelfahd.account.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name="account_movements", indexes={
    @Index(name="idx_movement_source_day", columnList="account_id, business_date")
})
public class AccountMovement {
    public enum State { PENDING, COMPLETED, FAILED, CANCELLED, REVERSED }
    @Id private String transactionId;
    private String accountId;
    private String destinationAccountId;
    private String counterparty;
    private String operationType;
    @Enumerated(EnumType.STRING) private Currency currency;
    @Enumerated(EnumType.STRING) private Currency destinationCurrency;
    @Column(precision=19,scale=2) private BigDecimal amount;
    @Column(precision=19,scale=2) private BigDecimal fees;
    @Column(precision=19,scale=2) private BigDecimal amountMad;
    @Column(precision=19,scale=2) private BigDecimal destinationAmount;
    private boolean credit;
    private LocalDate businessDate;
    private Instant createdAt;
    @Enumerated(EnumType.STRING) private State state;

    protected AccountMovement() {}
    public AccountMovement(String transactionId, String accountId, String destinationAccountId,
            String counterparty, String operationType, Currency currency, Currency destinationCurrency,
            BigDecimal amount, BigDecimal fees, BigDecimal amountMad, BigDecimal destinationAmount,
            boolean credit, LocalDate businessDate, Instant createdAt) {
        this.transactionId=transactionId; this.accountId=accountId;
        this.destinationAccountId=destinationAccountId; this.counterparty=counterparty;
        this.operationType=operationType; this.currency=currency; this.destinationCurrency=destinationCurrency;
        this.amount=amount; this.fees=fees; this.amountMad=amountMad;
        this.destinationAmount=destinationAmount; this.credit=credit; this.businessDate=businessDate;
        this.createdAt=createdAt; this.state=State.PENDING;
    }
    public String getTransactionId() { return transactionId; }
    public String getAccountId() { return accountId; }
    public String getDestinationAccountId() { return destinationAccountId; }
    public String getCounterparty() { return counterparty; }
    public String getOperationType() { return operationType; }
    public Currency getCurrency() { return currency; }
    public Currency getDestinationCurrency() { return destinationCurrency; }
    public BigDecimal getAmount() { return amount; }
    public BigDecimal getFees() { return fees; }
    public BigDecimal getAmountMad() { return amountMad; }
    public BigDecimal getDestinationAmount() { return destinationAmount; }
    public boolean isCredit() { return credit; }
    public LocalDate getBusinessDate() { return businessDate; }
    public Instant getCreatedAt() { return createdAt; }
    public State getState() { return state; }
    public void transition(State next) { state=next; }
}
