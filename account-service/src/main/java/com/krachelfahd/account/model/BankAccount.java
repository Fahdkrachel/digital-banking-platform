package com.krachelfahd.account.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "bank_accounts")
public class BankAccount {
    @Id @Column(length = 40) private String id;
    @Column(nullable = false, unique = true) private String iban;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private AccountType type;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Currency currency;
    @Column(name = "book_balance", precision = 19, scale = 2, nullable = false) private BigDecimal bookBalance;
    @Column(name = "reserved_amount", precision = 19, scale = 2, nullable = false) private BigDecimal reservedAmount;
    @Column(name = "withdrawal_limit", precision = 19, scale = 2, nullable = false) private BigDecimal withdrawalLimit;
    @Column(name = "card_limit", precision = 19, scale = 2, nullable = false) private BigDecimal cardLimit;
    @Column(name = "transfer_limit", precision = 19, scale = 2, nullable = false) private BigDecimal transferLimit;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private AccountStatus status;
    @Version private Long version;

    protected BankAccount() {}
    public BankAccount(Customer customer, String iban, AccountType type, Currency currency,
                       BigDecimal openingBalance, BigDecimal withdrawalLimit, BigDecimal cardLimit,
                       BigDecimal transferLimit) {
        this.id = "ACC-" + UUID.randomUUID();
        this.customer = customer;
        this.iban = iban;
        this.type = type;
        this.currency = currency;
        this.bookBalance = openingBalance;
        this.reservedAmount = new BigDecimal("0.00");
        this.withdrawalLimit = withdrawalLimit;
        this.cardLimit = cardLimit;
        this.transferLimit = transferLimit;
        this.status = AccountStatus.ACTIF;
    }
    public BigDecimal availableBalance() { return bookBalance.subtract(reservedAmount); }
    public boolean canDebit(BigDecimal amount) {
        return status == AccountStatus.ACTIF && amount != null && amount.signum() > 0
                && availableBalance().compareTo(amount) >= 0;
    }
    public void changeLimits(BigDecimal withdrawal, BigDecimal card, BigDecimal transfer) {
        withdrawalLimit = withdrawal; cardLimit = card; transferLimit = transfer;
    }
    public void close() { status = AccountStatus.CLOTURE; }
    public void reserve(BigDecimal amount) {
        if (!canDebit(amount)) throw new IllegalStateException("Solde insuffisant");
        reservedAmount=reservedAmount.add(amount);
    }
    public void release(BigDecimal amount) {
        if (amount.signum()<=0 || reservedAmount.compareTo(amount)<0) throw new IllegalStateException("Réservation invalide");
        reservedAmount=reservedAmount.subtract(amount);
    }
    public void debit(BigDecimal amount) {
        if (!canDebit(amount)) throw new IllegalStateException("Solde insuffisant");
        bookBalance=bookBalance.subtract(amount);
    }
    public void credit(BigDecimal amount) {
        if (status!=AccountStatus.ACTIF || amount==null || amount.signum()<=0) throw new IllegalStateException("Crédit invalide");
        bookBalance=bookBalance.add(amount);
    }
    public String getId() { return id; }
    public String getIban() { return iban; }
    public Customer getCustomer() { return customer; }
    public AccountType getType() { return type; }
    public Currency getCurrency() { return currency; }
    public BigDecimal getBookBalance() { return bookBalance; }
    public BigDecimal getReservedAmount() { return reservedAmount; }
    public BigDecimal getWithdrawalLimit() { return withdrawalLimit; }
    public BigDecimal getCardLimit() { return cardLimit; }
    public BigDecimal getTransferLimit() { return transferLimit; }
    public AccountStatus getStatus() { return status; }
}
