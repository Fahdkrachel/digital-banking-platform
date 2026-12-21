package com.krachelfahd.transaction.integration;

import com.krachelfahd.transaction.client.AccountClient;
import com.krachelfahd.transaction.domain.TransactionMessages.*;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

@Component
@ProcessingGroup("account-movements")
public class AccountMovementHandler {
    private final AccountClient accounts;
    public AccountMovementHandler(AccountClient accounts) { this.accounts=accounts; }
    @EventHandler public void on(Completed event) { accounts.transition(event.id(),"COMPLETED"); }
    @EventHandler public void on(Failed event) { accounts.transition(event.id(),"FAILED"); }
    @EventHandler public void on(Cancelled event) { accounts.transition(event.id(),"CANCELLED"); }
    @EventHandler public void on(Reversed event) { accounts.transition(event.id(),"REVERSED"); }
}
