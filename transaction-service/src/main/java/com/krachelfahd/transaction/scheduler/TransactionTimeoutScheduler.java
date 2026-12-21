package com.krachelfahd.transaction.scheduler;

import com.krachelfahd.transaction.model.TransactionStatus;
import com.krachelfahd.transaction.repository.TransactionViewRepository;
import com.krachelfahd.transaction.service.TransactionService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Component
public class TransactionTimeoutScheduler {
    private final TransactionViewRepository views;
    private final TransactionService service;
    public TransactionTimeoutScheduler(TransactionViewRepository views, TransactionService service) {
        this.views=views; this.service=service;
    }
    @Scheduled(fixedDelayString="${transactions.timeout-check-ms:60000}")
    public void expire() {
        for (var view : views.findByStatusAndCreatedAtBefore(TransactionStatus.PENDING,Instant.now().minus(72,ChronoUnit.HOURS))) {
            try { service.fail(view.toResponse().id(),"TIMEOUT"); }
            catch (RuntimeException ex) {
                // Une transition concurrente peut avoir déjà terminé la transaction.
                org.slf4j.LoggerFactory.getLogger(getClass()).warn("Expiration non appliquée : {}",view.toResponse().id(),ex);
            }
        }
    }
}
