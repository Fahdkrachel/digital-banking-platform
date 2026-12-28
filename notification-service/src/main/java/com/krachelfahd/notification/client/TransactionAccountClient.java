package com.krachelfahd.notification.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class TransactionAccountClient {
    private final RestClient client;
    private final ServiceTokenProvider tokens;
    @org.springframework.beans.factory.annotation.Autowired
    public TransactionAccountClient(@Value("${clients.transaction.url}") String url, ServiceTokenProvider tokens) {
        client=RestClient.create(url);
        this.tokens=tokens;
    }
    public TransactionAccountClient(String url) { client=RestClient.create(url); tokens=null; }
    @JsonIgnoreProperties(ignoreUnknown=true)
    public record Transaction(String accountId) {}
    public String accountId(String transactionId) {
        var request=client.get();
        if (tokens!=null) request.header("Authorization", "Bearer " + tokens.token());
        Transaction transaction=request.uri("/api/transactions/{id}",transactionId).retrieve().body(Transaction.class);
        if (transaction==null || transaction.accountId()==null)
            throw new IllegalStateException("Compte de transaction indisponible");
        return transaction.accountId();
    }
}
