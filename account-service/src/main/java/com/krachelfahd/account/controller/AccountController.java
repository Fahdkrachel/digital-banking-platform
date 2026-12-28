package com.krachelfahd.account.controller;

import com.krachelfahd.account.dto.AccountDtos.*;
import com.krachelfahd.account.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api")
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "bearerAuth")
public class AccountController {
    private final AccountService service;
    public AccountController(AccountService service) { this.service = service; }

    @PostMapping("/customers") @ResponseStatus(HttpStatus.CREATED)
    public CustomerResponse createCustomer(@Valid @RequestBody CreateCustomer request) {
        return service.createCustomer(request);
    }
    @GetMapping("/customers/{id}")
    public CustomerResponse customer(@PathVariable Long id) { return service.getCustomer(id); }
    @PostMapping("/accounts") @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse createAccount(@Valid @RequestBody CreateAccount request) {
        return service.createAccount(request);
    }
    @GetMapping("/accounts")
    public List<AccountResponse> list() { return service.listAccounts(); }
    @GetMapping("/accounts/{id}")
    public AccountResponse get(@PathVariable String id) { return service.getAccount(id); }
    @GetMapping("/customers/{id}/accounts")
    public List<AccountResponse> byCustomer(@PathVariable Long id) { return service.byCustomer(id); }
    @PatchMapping("/accounts/{id}/limits")
    public AccountResponse limits(@PathVariable String id, @Valid @RequestBody ChangeLimits request) {
        return service.changeLimits(id, request);
    }
    @PostMapping("/accounts/{id}/close")
    public AccountResponse close(@PathVariable String id) { return service.closeAccount(id); }
    @PostMapping("/accounts/{id}/card") @ResponseStatus(HttpStatus.CREATED)
    public CardResponse card(@PathVariable String id, @Valid @RequestBody CreateCard request) {
        return service.createCard(id, request);
    }
}
