package com.krachelfahd.account.service;

import com.krachelfahd.account.dto.AccountDtos.*;
import com.krachelfahd.account.model.*;
import com.krachelfahd.account.repository.AccountRepository;
import com.krachelfahd.account.repository.CardRepository;
import com.krachelfahd.account.repository.CustomerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private AccountRepository accounts;

    @Mock
    private CustomerRepository customers;

    @Mock
    private CardRepository cards;

    @InjectMocks
    private AccountService service;

    private Customer customerWithId(Long id) {
        Customer customer = new Customer("Ali", "ali@kbank.ma", "AG01");
        ReflectionTestUtils.setField(customer, "id", id);
        return customer;
    }

    private BankAccount accountOf(Customer customer, AccountType type, Currency currency, String balance) {
        return new BankAccount(
                customer,
                "MA6400011122233344455566",
                type,
                currency,
                new BigDecimal(balance),
                new BigDecimal("3000.00"),
                new BigDecimal("10000.00"),
                new BigDecimal("20000.00")
        );
    }

    private void assertStatus(Runnable action, HttpStatus expectedStatus) {
        assertThatThrownBy(action::run)
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(expectedStatus);
    }

    // --- createCustomer ---

    @Test
    void createCustomer_savesAndReturnsResponse() {
        Customer saved = customerWithId(1L);
        when(customers.save(any(Customer.class))).thenReturn(saved);

        CustomerResponse response = service.createCustomer(
                new CreateCustomer("Ali", "ali@kbank.ma", "AG01")
        );

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.name()).isEqualTo("Ali");
        assertThat(response.email()).isEqualTo("ali@kbank.ma");
        assertThat(response.branchCode()).isEqualTo("AG01");
        verify(customers).save(any(Customer.class));
    }

    // --- createAccount ---

    @ParameterizedTest
    @CsvSource({
            "ESSENTIEL, MAD, 200.00, 3000.00, 10000.00, 20000.00",
            "PREMIUM, MAD, 5000.00, 8000.00, 30000.00, 100000.00",
            "PRO, MAD, 10000.00, 15000.00, 100000.00, 500000.00",
            "EPARGNE_PLUS, MAD, 1000.00, 0.00, 0.00, 100000.00",
            "ESSENTIEL, EUR, 20.00, 3000.00, 10000.00, 20000.00",
            "PREMIUM, USD, 500.00, 8000.00, 30000.00, 100000.00",
            "EPARGNE_PLUS, EUR, 100.00, 0.00, 0.00, 100000.00"
    })
    void createAccount_succeedsWithMinimumDepositAndSetsTypeLimits(
            AccountType type,
            Currency currency,
            BigDecimal deposit,
            BigDecimal expectedWithdrawal,
            BigDecimal expectedCard,
            BigDecimal expectedTransfer
    ) {
        Customer customer = customerWithId(1L);
        when(customers.findById(1L)).thenReturn(Optional.of(customer));
        when(accounts.existsByIban("MA01")).thenReturn(false);
        when(accounts.save(any(BankAccount.class))).thenAnswer(inv -> inv.getArgument(0));

        AccountResponse response = service.createAccount(
                new CreateAccount(1L, "MA01", type, currency, deposit)
        );

        assertThat(response.customerId()).isEqualTo(1L);
        assertThat(response.type()).isEqualTo(type);
        assertThat(response.currency()).isEqualTo(currency);
        assertThat(response.bookBalance()).isEqualByComparingTo(deposit);
        assertThat(response.availableBalance()).isEqualByComparingTo(deposit);
        assertThat(response.withdrawalLimit()).isEqualByComparingTo(expectedWithdrawal);
        assertThat(response.cardLimit()).isEqualByComparingTo(expectedCard);
        assertThat(response.transferLimit()).isEqualByComparingTo(expectedTransfer);
        assertThat(response.status()).isEqualTo(AccountStatus.ACTIF);
    }

    @Test
    void createAccount_throwsNotFoundWhenCustomerMissing() {
        when(customers.findById(99L)).thenReturn(Optional.empty());

        CreateAccount req = new CreateAccount(99L, "MA01", AccountType.ESSENTIEL, Currency.MAD, new BigDecimal("200.00"));

        assertStatus(() -> service.createAccount(req), HttpStatus.NOT_FOUND);
        verify(accounts, never()).save(any());
    }

    @Test
    void createAccount_throwsConflictWhenIbanAlreadyExists() {
        when(customers.findById(1L)).thenReturn(Optional.of(customerWithId(1L)));
        when(accounts.existsByIban("MA01")).thenReturn(true);

        CreateAccount req = new CreateAccount(1L, "MA01", AccountType.ESSENTIEL, Currency.MAD, new BigDecimal("200.00"));

        assertStatus(() -> service.createAccount(req), HttpStatus.CONFLICT);
        verify(accounts, never()).save(any());
    }

    @Test
    void createAccount_throwsBadRequestForProInNonMadCurrency() {
        when(customers.findById(1L)).thenReturn(Optional.of(customerWithId(1L)));
        when(accounts.existsByIban("MA01")).thenReturn(false);

        CreateAccount req = new CreateAccount(1L, "MA01", AccountType.PRO, Currency.EUR, new BigDecimal("10000.00"));

        assertStatus(() -> service.createAccount(req), HttpStatus.BAD_REQUEST);
        verify(accounts, never()).save(any());
    }

    @ParameterizedTest
    @CsvSource({
            "ESSENTIEL, MAD, 199.99",
            "PREMIUM, MAD, 4999.99",
            "PRO, MAD, 9999.99",
            "EPARGNE_PLUS, MAD, 999.99",
            "ESSENTIEL, EUR, 19.99",
            "PREMIUM, USD, 499.99",
            "EPARGNE_PLUS, EUR, 99.99"
    })
    void createAccount_throwsBadRequestWhenDepositBelowMinimum(AccountType type, Currency currency, BigDecimal deposit) {
        when(customers.findById(1L)).thenReturn(Optional.of(customerWithId(1L)));
        when(accounts.existsByIban("MA01")).thenReturn(false);

        CreateAccount req = new CreateAccount(1L, "MA01", type, currency, deposit);

        assertStatus(() -> service.createAccount(req), HttpStatus.BAD_REQUEST);
        verify(accounts, never()).save(any());
    }

    // --- getAccount / listAccounts / byCustomer ---

    @Test
    void getAccount_returnsAccountWhenFound() {
        BankAccount account = accountOf(customerWithId(1L), AccountType.ESSENTIEL, Currency.MAD, "500.00");
        when(accounts.findById(account.getId())).thenReturn(Optional.of(account));

        AccountResponse response = service.getAccount(account.getId());

        assertThat(response.id()).isEqualTo(account.getId());
        assertThat(response.bookBalance()).isEqualByComparingTo("500.00");
    }

    @Test
    void getAccount_throwsNotFoundWhenMissing() {
        when(accounts.findById("ACC-UNKNOWN")).thenReturn(Optional.empty());

        assertStatus(() -> service.getAccount("ACC-UNKNOWN"), HttpStatus.NOT_FOUND);
    }

    @Test
    void listAccounts_returnsMappedAccounts() {
        Customer customer = customerWithId(1L);
        BankAccount a1 = accountOf(customer, AccountType.ESSENTIEL, Currency.MAD, "300.00");
        BankAccount a2 = accountOf(customer, AccountType.EPARGNE_PLUS, Currency.MAD, "1500.00");
        when(accounts.findAll()).thenReturn(List.of(a1, a2));

        List<AccountResponse> result = service.listAccounts();

        assertThat(result).hasSize(2)
                .extracting(AccountResponse::type)
                .containsExactly(AccountType.ESSENTIEL, AccountType.EPARGNE_PLUS);
    }

    @Test
    void byCustomer_returnsCustomerAccountsWhenCustomerExists() {
        Customer customer = customerWithId(1L);
        BankAccount account = accountOf(customer, AccountType.ESSENTIEL, Currency.MAD, "300.00");
        when(customers.existsById(1L)).thenReturn(true);
        when(accounts.findByCustomerId(1L)).thenReturn(List.of(account));

        List<AccountResponse> result = service.byCustomer(1L);

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().customerId()).isEqualTo(1L);
    }

    @Test
    void byCustomer_throwsNotFoundWhenCustomerMissing() {
        when(customers.existsById(99L)).thenReturn(false);

        assertStatus(() -> service.byCustomer(99L), HttpStatus.NOT_FOUND);
        verify(accounts, never()).findByCustomerId(any());
    }

    // --- changeLimits ---

    @Test
    void changeLimits_updatesLimitsWhenWithinMaximum() {
        BankAccount account = accountOf(customerWithId(1L), AccountType.ESSENTIEL, Currency.MAD, "500.00");
        when(accounts.findById(account.getId())).thenReturn(Optional.of(account));

        AccountResponse response = service.changeLimits(
                account.getId(),
                new ChangeLimits(new BigDecimal("2500.00"), new BigDecimal("8000.00"), new BigDecimal("15000.00"))
        );

        assertThat(response.withdrawalLimit()).isEqualByComparingTo("2500.00");
        assertThat(response.cardLimit()).isEqualByComparingTo("8000.00");
        assertThat(response.transferLimit()).isEqualByComparingTo("15000.00");
    }

    @ParameterizedTest
    @CsvSource({
            "3000.01, 10000.00, 20000.00",
            "3000.00, 10000.01, 20000.00",
            "3000.00, 10000.00, 20000.01"
    })
    void changeLimits_throwsBadRequestWhenAnyLimitExceedsMaximum(
            BigDecimal withdrawal,
            BigDecimal card,
            BigDecimal transfer
    ) {
        BankAccount account = accountOf(customerWithId(1L), AccountType.ESSENTIEL, Currency.MAD, "500.00");
        when(accounts.findById(account.getId())).thenReturn(Optional.of(account));

        assertStatus(
                () -> service.changeLimits(account.getId(), new ChangeLimits(withdrawal, card, transfer)),
                HttpStatus.BAD_REQUEST
        );
    }

    @Test
    void changeLimits_throwsConflictWhenAccountClosed() {
        BankAccount account = accountOf(customerWithId(1L), AccountType.ESSENTIEL, Currency.MAD, "0.00");
        account.close();
        when(accounts.findById(account.getId())).thenReturn(Optional.of(account));

        assertStatus(
                () -> service.changeLimits(account.getId(), new ChangeLimits(
                        new BigDecimal("1000.00"), new BigDecimal("1000.00"), new BigDecimal("1000.00"))),
                HttpStatus.CONFLICT
        );
    }

    // --- closeAccount ---

    @Test
    void closeAccount_closesAccountAndDeactivatesCardWhenBalanceAndReservedAreZero() {
        BankAccount account = accountOf(customerWithId(1L), AccountType.ESSENTIEL, Currency.MAD, "0.00");
        BankCard card = new BankCard(account, "1234", CardType.CLASSIC);
        when(accounts.findForUpdate(account.getId())).thenReturn(Optional.of(account));
        when(cards.findByAccountId(account.getId())).thenReturn(Optional.of(card));

        AccountResponse response = service.closeAccount(account.getId());

        assertThat(response.status()).isEqualTo(AccountStatus.CLOTURE);
        assertThat(card.isActive()).isFalse();
    }

    @Test
    void closeAccount_closesAccountWhenNoCardExists() {
        BankAccount account = accountOf(customerWithId(1L), AccountType.ESSENTIEL, Currency.MAD, "0.00");
        when(accounts.findForUpdate(account.getId())).thenReturn(Optional.of(account));
        when(cards.findByAccountId(account.getId())).thenReturn(Optional.empty());

        AccountResponse response = service.closeAccount(account.getId());

        assertThat(response.status()).isEqualTo(AccountStatus.CLOTURE);
    }

    @Test
    void closeAccount_throwsConflictWhenBalanceNonZero() {
        BankAccount account = accountOf(customerWithId(1L), AccountType.ESSENTIEL, Currency.MAD, "10.00");
        when(accounts.findForUpdate(account.getId())).thenReturn(Optional.of(account));

        assertStatus(() -> service.closeAccount(account.getId()), HttpStatus.CONFLICT);
        assertThat(account.getStatus()).isEqualTo(AccountStatus.ACTIF);
        verify(cards, never()).findByAccountId(any());
    }

    @Test
    void closeAccount_throwsConflictWhenReservedAmountNonZero() {
        BankAccount account = accountOf(customerWithId(1L), AccountType.ESSENTIEL, Currency.MAD, "0.00");
        ReflectionTestUtils.setField(account, "reservedAmount", new BigDecimal("25.00"));
        when(accounts.findForUpdate(account.getId())).thenReturn(Optional.of(account));

        assertStatus(() -> service.closeAccount(account.getId()), HttpStatus.CONFLICT);
        assertThat(account.getStatus()).isEqualTo(AccountStatus.ACTIF);
    }

    @Test
    void closeAccount_throwsConflictWhenAlreadyClosed() {
        BankAccount account = accountOf(customerWithId(1L), AccountType.ESSENTIEL, Currency.MAD, "0.00");
        account.close();
        when(accounts.findForUpdate(account.getId())).thenReturn(Optional.of(account));

        assertStatus(() -> service.closeAccount(account.getId()), HttpStatus.CONFLICT);
    }

    // --- createCard ---

    @ParameterizedTest
    @CsvSource({
            "ESSENTIEL, CLASSIC",
            "PREMIUM, GOLD",
            "PRO, BUSINESS"
    })
    void createCard_succeedsForMatchingAccountAndCardType(AccountType accountType, CardType cardType) {
        BankAccount account = accountOf(customerWithId(1L), accountType, Currency.MAD, "500.00");
        when(accounts.findById(account.getId())).thenReturn(Optional.of(account));
        when(cards.findByAccountId(account.getId())).thenReturn(Optional.empty());
        when(cards.save(any(BankCard.class))).thenAnswer(inv -> {
            BankCard c = inv.getArgument(0);
            ReflectionTestUtils.setField(c, "id", 10L);
            return c;
        });

        CardResponse response = service.createCard(account.getId(), new CreateCard(cardType, "4321"));

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.accountId()).isEqualTo(account.getId());
        assertThat(response.type()).isEqualTo(cardType);
        assertThat(response.lastFour()).isEqualTo("4321");
        assertThat(response.active()).isTrue();
    }

    @Test
    void createCard_throwsBadRequestForSavingsAccount() {
        BankAccount account = accountOf(customerWithId(1L), AccountType.EPARGNE_PLUS, Currency.MAD, "1000.00");
        when(accounts.findById(account.getId())).thenReturn(Optional.of(account));

        assertStatus(() -> service.createCard(account.getId(), new CreateCard(CardType.CLASSIC, "1234")), HttpStatus.BAD_REQUEST);
        verify(cards, never()).save(any());
    }

    @Test
    void createCard_throwsBadRequestForIncompatibleCardType() {
        BankAccount account = accountOf(customerWithId(1L), AccountType.ESSENTIEL, Currency.MAD, "500.00");
        when(accounts.findById(account.getId())).thenReturn(Optional.of(account));

        assertStatus(() -> service.createCard(account.getId(), new CreateCard(CardType.GOLD, "1234")), HttpStatus.BAD_REQUEST);
        verify(cards, never()).save(any());
    }

    @Test
    void createCard_throwsConflictWhenCardAlreadyExists() {
        BankAccount account = accountOf(customerWithId(1L), AccountType.ESSENTIEL, Currency.MAD, "500.00");
        BankCard existing = new BankCard(account, "9999", CardType.CLASSIC);
        when(accounts.findById(account.getId())).thenReturn(Optional.of(account));
        when(cards.findByAccountId(account.getId())).thenReturn(Optional.of(existing));

        assertStatus(() -> service.createCard(account.getId(), new CreateCard(CardType.CLASSIC, "1234")), HttpStatus.CONFLICT);
        verify(cards, never()).save(any());
    }

    @Test
    void createCard_throwsConflictWhenAccountClosed() {
        BankAccount account = accountOf(customerWithId(1L), AccountType.ESSENTIEL, Currency.MAD, "0.00");
        account.close();
        when(accounts.findById(account.getId())).thenReturn(Optional.of(account));

        assertStatus(() -> service.createCard(account.getId(), new CreateCard(CardType.CLASSIC, "1234")), HttpStatus.CONFLICT);
        verify(cards, never()).save(any());
    }
}
