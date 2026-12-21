package com.krachelfahd.account.service;

import com.krachelfahd.account.dto.AccountDtos.*;
import com.krachelfahd.account.model.*;
import com.krachelfahd.account.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.util.List;

@Service
@Transactional
public class AccountService {
    private final AccountRepository accounts;
    private final CustomerRepository customers;
    private final CardRepository cards;

    public AccountService(AccountRepository accounts, CustomerRepository customers, CardRepository cards) {
        this.accounts = accounts; this.customers = customers; this.cards = cards;
    }

    public CustomerResponse createCustomer(CreateCustomer request) {
        Customer c = customers.save(new Customer(request.name(), request.email(), request.branchCode()));
        return new CustomerResponse(c.getId(), c.getName(), c.getEmail(), c.getBranchCode());
    }

    @Transactional(readOnly = true)
    public CustomerResponse getCustomer(Long id) {
        Customer c=customers.findById(id).orElseThrow(() -> missing("Client introuvable"));
        return new CustomerResponse(c.getId(),c.getName(),c.getEmail(),c.getBranchCode());
    }

    public AccountResponse createAccount(CreateAccount request) {
        Customer customer = customers.findById(request.customerId()).orElseThrow(() -> missing("Client introuvable"));
        if (accounts.existsByIban(request.iban())) throw conflict("IBAN déjà utilisé");
        if (request.type() == AccountType.PRO && request.currency() != Currency.MAD)
            throw bad("Le compte Pro est disponible en MAD");
        BigDecimal minimum = minimumDeposit(request.type(), request.currency());
        if (request.openingDeposit().compareTo(minimum) < 0) throw bad("Dépôt initial minimal : " + minimum);
        Limits max = limits(request.type());
        BankAccount account = new BankAccount(customer, request.iban(), request.type(), request.currency(),
                request.openingDeposit(), max.withdrawal(), max.card(), max.transfer());
        return response(accounts.save(account));
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccount(String id) { return response(find(id)); }

    @Transactional(readOnly = true)
    public List<AccountResponse> listAccounts() { return accounts.findAll().stream().map(this::response).toList(); }

    @Transactional(readOnly = true)
    public List<AccountResponse> byCustomer(Long id) {
        if (!customers.existsById(id)) throw missing("Client introuvable");
        return accounts.findByCustomerId(id).stream().map(this::response).toList();
    }

    public AccountResponse changeLimits(String id, ChangeLimits request) {
        BankAccount a = active(id);
        Limits max = limits(a.getType());
        if (request.withdrawalLimit().compareTo(max.withdrawal()) > 0
                || request.cardLimit().compareTo(max.card()) > 0
                || request.transferLimit().compareTo(max.transfer()) > 0)
            throw bad("Un plafond dépasse le maximum du type de compte");
        a.changeLimits(request.withdrawalLimit(), request.cardLimit(), request.transferLimit());
        return response(a);
    }

    public AccountResponse closeAccount(String id) {
        BankAccount a = accounts.findForUpdate(id).orElseThrow(() -> missing("Compte introuvable"));
        if (a.getStatus() != AccountStatus.ACTIF) throw conflict("Compte clôturé");
        if (a.getBookBalance().signum() != 0 || a.getReservedAmount().signum() != 0)
            throw conflict("Le solde et les réservations doivent être nuls");
        a.close();
        cards.findByAccountId(id).ifPresent(BankCard::deactivate);
        return response(a);
    }

    public CardResponse createCard(String id, CreateCard request) {
        BankAccount a = active(id);
        CardType expected = switch (a.getType()) {
            case ESSENTIEL -> CardType.CLASSIC;
            case PREMIUM -> CardType.GOLD;
            case PRO -> CardType.BUSINESS;
            case EPARGNE_PLUS -> throw bad("Un compte épargne ne possède pas de carte");
        };
        if (request.type() != expected) throw bad("Type de carte incompatible");
        if (cards.findByAccountId(id).isPresent()) throw conflict("Une carte existe déjà");
        BankCard c = cards.save(new BankCard(a, request.lastFour(), request.type()));
        return new CardResponse(c.getId(), id, c.getType(), c.getLastFour(), c.isActive());
    }

    private BankAccount find(String id) { return accounts.findById(id).orElseThrow(() -> missing("Compte introuvable")); }
    private BankAccount active(String id) {
        BankAccount a = find(id);
        if (a.getStatus() != AccountStatus.ACTIF) throw conflict("Compte clôturé");
        return a;
    }
    private AccountResponse response(BankAccount a) {
        return new AccountResponse(a.getId(), a.getIban(), a.getCustomer().getId(), a.getType(), a.getCurrency(),
                a.getBookBalance(), a.availableBalance(), a.getReservedAmount(), a.getWithdrawalLimit(),
                a.getCardLimit(), a.getTransferLimit(), a.getStatus());
    }
    private record Limits(BigDecimal withdrawal, BigDecimal card, BigDecimal transfer) {}
    private Limits limits(AccountType type) {
        return switch (type) {
            case ESSENTIEL -> new Limits(n(3000), n(10000), n(20000));
            case PREMIUM -> new Limits(n(8000), n(30000), n(100000));
            case PRO -> new Limits(n(15000), n(100000), n(500000));
            case EPARGNE_PLUS -> new Limits(n(0), n(0), n(100000));
        };
    }
    private BigDecimal minimumDeposit(AccountType type, Currency currency) {
        if (currency != Currency.MAD) return n(type == AccountType.ESSENTIEL ? 20 : type == AccountType.PREMIUM ? 500 : 100);
        return n(switch (type) {
            case ESSENTIEL -> 200;
            case PREMIUM -> 5000;
            case PRO -> 10000;
            case EPARGNE_PLUS -> 1000;
        });
    }
    private BigDecimal n(int n) { return BigDecimal.valueOf(n).setScale(2); }
    private ResponseStatusException missing(String message) { return new ResponseStatusException(HttpStatus.NOT_FOUND, message); }
    private ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT, message); }
    private ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
}
