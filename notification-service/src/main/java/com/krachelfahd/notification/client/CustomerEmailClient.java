package com.krachelfahd.notification.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class CustomerEmailClient {
    private final RestClient client;
    public CustomerEmailClient(@Value("${clients.account.url}") String url) {
        client=RestClient.create(url);
    }
    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown=true)
    public record Account(Long customerId) {}
    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown=true)
    public record Customer(String email) {}
    public String email(String accountId) {
        Account account=client.get().uri("/api/accounts/{id}",accountId).retrieve().body(Account.class);
        if (account==null || account.customerId()==null) throw new IllegalStateException("Compte introuvable");
        Customer customer=client.get().uri("/api/customers/{id}",account.customerId()).retrieve().body(Customer.class);
        if (customer==null || customer.email()==null || customer.email().isBlank())
            throw new IllegalStateException("Adresse indisponible");
        return customer.email();
    }
}
