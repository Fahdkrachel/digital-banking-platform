package com.krachelfahd.transaction.service;

import com.krachelfahd.transaction.client.AccountClient;
import com.krachelfahd.transaction.client.FeesFxClient;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.springframework.stereotype.Service;

@Service
public class PartnerQueryService {
    private final AccountClient accounts;
    private final FeesFxClient fees;

    public PartnerQueryService(AccountClient accounts, FeesFxClient fees) {
        this.accounts=accounts;
        this.fees=fees;
    }

    @CircuitBreaker(name="accountQueries")
    public AccountClient.Account account(String id) { return accounts.get(id); }

    @CircuitBreaker(name="feesQueries")
    public FeesFxClient.FeeResponse calculate(FeesFxClient.FeeRequest request) { return fees.calculate(request); }

    @CircuitBreaker(name="feesQueries")
    public FeesFxClient.ConversionResponse convert(FeesFxClient.ConversionRequest request) { return fees.convert(request); }
}
