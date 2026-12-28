package com.krachelfahd.notification.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class CustomerEmailClient {
    private final RestClient client;
    private final ServiceTokenProvider tokens;
    @org.springframework.beans.factory.annotation.Autowired
    public CustomerEmailClient(@Value("${clients.account.url}") String url, ServiceTokenProvider tokens) {
        client=RestClient.create(url);
        this.tokens=tokens;
    }
    public CustomerEmailClient(String url) { client=RestClient.create(url); tokens=null; }
    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown=true)
    public record Account(Long customerId) {}
    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown=true)
    public record Customer(String email) {}
    public String email(String accountId) {
        var accountRequest=client.get();
        if (tokens!=null) accountRequest.header("Authorization", "Bearer " + tokens.token());
        Account account=accountRequest.uri("/api/accounts/{id}",accountId).retrieve().body(Account.class);
        if (account==null || account.customerId()==null) throw new IllegalStateException("Compte introuvable");
        var customerRequest=client.get();
        if (tokens!=null) customerRequest.header("Authorization", "Bearer " + tokens.token());
        Customer customer=customerRequest.uri("/api/customers/{id}",account.customerId()).retrieve().body(Customer.class);
        if (customer==null || customer.email()==null || customer.email().isBlank())
            throw new IllegalStateException("Adresse indisponible");
        return customer.email();
    }
}
