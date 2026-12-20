package com.krachelfahd.account.model;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class BankAccountTest {

    private BankAccount newAccount(BigDecimal openingBalance) {
        Customer customer = new Customer("Ali", "ali@kbank.ma", "AG01");
        return new BankAccount(
                customer,
                "MA6400011122233344455566",
                AccountType.ESSENTIEL,
                Currency.MAD,
                openingBalance,
                new BigDecimal("3000.00"),
                new BigDecimal("10000.00"),
                new BigDecimal("20000.00")
        );
    }

    @Test
    void constructor_initializesDefaultValues() {
        BankAccount account = newAccount(new BigDecimal("500.00"));

        assertThat(account.getId()).startsWith("ACC-");
        assertThat(account.getStatus()).isEqualTo(AccountStatus.ACTIF);
        assertThat(account.getBookBalance()).isEqualByComparingTo("500.00");
        assertThat(account.getReservedAmount()).isEqualByComparingTo("0.00");
        assertThat(account.availableBalance()).isEqualByComparingTo("500.00");
    }

    @Test
    void availableBalance_subtractsReservedAmount() {
        BankAccount account = newAccount(new BigDecimal("500.00"));
        ReflectionTestUtils.setField(account, "reservedAmount", new BigDecimal("120.50"));

        assertThat(account.availableBalance()).isEqualByComparingTo("379.50");
    }

    @Test
    void canDebit_returnsTrueWhenActiveAndBalanceSufficient() {
        BankAccount account = newAccount(new BigDecimal("500.00"));
        ReflectionTestUtils.setField(account, "reservedAmount", new BigDecimal("100.00"));

        assertThat(account.canDebit(new BigDecimal("400.00"))).isTrue();
        assertThat(account.canDebit(new BigDecimal("250.00"))).isTrue();
    }

    @Test
    void canDebit_returnsFalseWhenAmountInvalidOrInsufficient() {
        BankAccount account = newAccount(new BigDecimal("500.00"));
        ReflectionTestUtils.setField(account, "reservedAmount", new BigDecimal("100.00"));

        assertThat(account.canDebit(null)).isFalse();
        assertThat(account.canDebit(BigDecimal.ZERO)).isFalse();
        assertThat(account.canDebit(new BigDecimal("-10.00"))).isFalse();
        assertThat(account.canDebit(new BigDecimal("400.01"))).isFalse();
    }

    @Test
    void canDebit_returnsFalseWhenAccountClosed() {
        BankAccount account = newAccount(new BigDecimal("500.00"));
        account.close();

        assertThat(account.getStatus()).isEqualTo(AccountStatus.CLOTURE);
        assertThat(account.canDebit(new BigDecimal("10.00"))).isFalse();
    }

    @Test
    void changeLimits_updatesAllThreeLimits() {
        BankAccount account = newAccount(new BigDecimal("500.00"));

        account.changeLimits(
                new BigDecimal("2000.00"),
                new BigDecimal("5000.00"),
                new BigDecimal("10000.00")
        );

        assertThat(account.getWithdrawalLimit()).isEqualByComparingTo("2000.00");
        assertThat(account.getCardLimit()).isEqualByComparingTo("5000.00");
        assertThat(account.getTransferLimit()).isEqualByComparingTo("10000.00");
    }

    @Test
    void bankCard_startsActiveAndCanBeDeactivated() {
        BankAccount account = newAccount(new BigDecimal("500.00"));
        BankCard card = new BankCard(account, "1234", CardType.CLASSIC);

        assertThat(card.isActive()).isTrue();
        assertThat(card.getLastFour()).isEqualTo("1234");
        assertThat(card.getType()).isEqualTo(CardType.CLASSIC);

        card.deactivate();

        assertThat(card.isActive()).isFalse();
    }
}
