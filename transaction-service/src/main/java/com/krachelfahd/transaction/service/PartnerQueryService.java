package com.krachelfahd.transaction.service;

import com.krachelfahd.transaction.client.AccountClient;
import com.krachelfahd.transaction.client.FeesFxClient;
import com.krachelfahd.transaction.client.KGuardClient;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.springframework.stereotype.Service;

@Service
public class PartnerQueryService {
    private final AccountClient accounts;
    private final FeesFxClient fees;
    private final KGuardClient guard;

    public PartnerQueryService(AccountClient accounts, FeesFxClient fees, KGuardClient guard) {
        this.accounts=accounts;
        this.fees=fees;
        this.guard=guard;
    }

    @CircuitBreaker(name="accountQueries")
    public AccountClient.Account account(String id) { return accounts.get(id); }

    @CircuitBreaker(name="feesQueries")
    public FeesFxClient.FeeResponse calculate(FeesFxClient.FeeRequest request) { return fees.calculate(request); }

    @CircuitBreaker(name="feesQueries")
    public FeesFxClient.ConversionResponse convert(FeesFxClient.ConversionRequest request) { return fees.convert(request); }

    @CircuitBreaker(name="guardQueries")
    public KGuardClient.Assessment assess(KGuardClient.Request request) { return guard.assess(request); }

    @CircuitBreaker(name="guardQueries")
    public KGuardClient.Assessment risk(String id) { return guard.get(id); }
}
