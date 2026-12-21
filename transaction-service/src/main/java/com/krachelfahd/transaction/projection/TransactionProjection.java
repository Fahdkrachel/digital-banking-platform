package com.krachelfahd.transaction.projection;

import com.krachelfahd.transaction.domain.TransactionMessages.*;
import com.krachelfahd.transaction.model.*;
import com.krachelfahd.transaction.repository.TransactionViewRepository;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.config.ProcessingGroup;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ProcessingGroup("transactions")
@Transactional
public class TransactionProjection {
    private final TransactionViewRepository repository;
    public TransactionProjection(TransactionViewRepository repository) { this.repository=repository; }
    @EventHandler public void on(Created e) {
        if (!repository.existsById(e.id())) repository.save(new TransactionView(e));
    }
    @EventHandler public void on(Completed e) { update(e.id(),TransactionStatus.COMPLETED,null,e.at()); }
    @EventHandler public void on(Failed e) { update(e.id(),TransactionStatus.FAILED,e.reason(),e.at()); }
    @EventHandler public void on(Cancelled e) { update(e.id(),TransactionStatus.CANCELLED,e.reason(),e.at()); }
    @EventHandler public void on(Reversed e) { update(e.id(),TransactionStatus.REVERSED,e.reason(),e.at()); }
    private void update(String id, TransactionStatus status, String reason, java.time.Instant at) {
        TransactionView view=repository.findById(id).orElseThrow();
        view.transition(status,reason,at);
        repository.save(view);
    }
}
