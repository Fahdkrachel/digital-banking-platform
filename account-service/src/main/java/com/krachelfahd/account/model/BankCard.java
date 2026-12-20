package com.krachelfahd.account.model;

import jakarta.persistence.*;

@Entity
@Table(name = "bank_cards")
public class BankCard {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @OneToOne(fetch = FetchType.LAZY) @JoinColumn(name = "account_id", nullable = false, unique = true)
    private BankAccount account;
    @Column(name = "last_four", length = 4, nullable = false) private String lastFour;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private CardType type;
    @Column(nullable = false) private boolean active;

    protected BankCard() {}
    public BankCard(BankAccount account, String lastFour, CardType type) {
        this.account = account; this.lastFour = lastFour; this.type = type; this.active = true;
    }
    public Long getId() { return id; }
    public String getLastFour() { return lastFour; }
    public CardType getType() { return type; }
    public boolean isActive() { return active; }
    public void deactivate() { active = false; }
}
