package com.krachelfahd.notification.integration;

import com.krachelfahd.transaction.domain.TransactionMessages.*;
import com.krachelfahd.transaction.domain.ComplaintMessages;
import com.krachelfahd.notification.model.TransactionRecipient;
import com.krachelfahd.notification.repository.TransactionRecipientRepository;
import com.krachelfahd.notification.service.NotificationService;
import com.krachelfahd.notification.client.TransactionAccountClient;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ProcessingGroup("notifications")
@Transactional
public class NotificationEventHandler {
    private final TransactionRecipientRepository recipients;
    private final NotificationService notifications;
    private final TransactionAccountClient transactions;
    public NotificationEventHandler(TransactionRecipientRepository recipients,NotificationService notifications,
                                    TransactionAccountClient transactions) {
        this.recipients=recipients; this.notifications=notifications; this.transactions=transactions;
    }
    @EventHandler public void on(Created event) {
        if (!recipients.existsById(event.id()))
            recipients.save(new TransactionRecipient(event.id(),event.accountId()));
    }
    @EventHandler public void on(Completed event) {
        enqueue(event.id(),"COMPLETED","Transaction terminée","Votre transaction a été terminée.");
    }
    @EventHandler public void on(Failed event) {
        enqueue(event.id(),"FAILED","Transaction échouée","Votre transaction a échoué.");
    }
    @EventHandler public void on(Reversed event) {
        enqueue(event.id(),"REVERSED","Transaction inversée","Votre transaction a été inversée.");
    }
    @EventHandler public void on(Cancelled event) {
        enqueue(event.id(),"CANCELLED","Transaction annulée","Votre transaction a été annulée.");
    }
    @EventHandler public void on(ComplaintMessages.Opened event) {
        notifications.enqueueEvent(event.complaintId()+":OPEN",event.accountId(),"Réclamation reçue",
                "Votre réclamation a été enregistrée. Dossier : "+event.complaintId());
    }
    @EventHandler public void on(ComplaintMessages.Decided event) {
        notifications.enqueueEvent(event.complaintId()+":DECISION",event.accountId(),"Décision de réclamation",
                "Votre réclamation "+event.complaintId()+ (event.accepted() ? " a été acceptée." : " a été refusée."));
    }
    private void enqueue(String id,String state,String subject,String message) {
        String account=recipients.findById(id).map(TransactionRecipient::getAccountId).orElseGet(() -> {
            String accountId=transactions.accountId(id);
            recipients.save(new TransactionRecipient(id,accountId));
            return accountId;
        });
        notifications.enqueueEvent(id+":"+state,account,subject,message+" Référence : "+id);
    }
}
