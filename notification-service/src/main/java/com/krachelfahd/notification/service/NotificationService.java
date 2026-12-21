package com.krachelfahd.notification.service;

import com.krachelfahd.notification.client.CustomerEmailClient;
import com.krachelfahd.notification.dto.NotificationDtos.*;
import com.krachelfahd.notification.model.*;
import com.krachelfahd.notification.repository.NotificationRepository;
import com.krachelfahd.notification.sender.EmailSender;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@Service
public class NotificationService {
    private final NotificationRepository repository;
    private final CustomerEmailClient customers;
    private final EmailSender sender;
    public NotificationService(NotificationRepository repository,CustomerEmailClient customers,EmailSender sender) {
        this.repository=repository; this.customers=customers; this.sender=sender;
    }
    @Transactional
    public Response enqueue(Send request) {
        return com.krachelfahd.notification.dto.NotificationDtos.from(repository.save(
                new Notification(UUID.randomUUID().toString(),null,request.recipient(),request.subject(),request.body())));
    }
    @Transactional
    public void enqueueEvent(String key,String accountId,String subject,String body) {
        if (!repository.existsById(key)) repository.save(new Notification(key,accountId,null,subject,body));
    }
    @Transactional
    public void deliver(String id) {
        Notification n=repository.findForUpdate(id).orElseThrow();
        if (n.getStatus()!=NotificationStatus.PENDING) return;
        try {
            String email=n.getRecipient()!=null ? n.getRecipient() : customers.email(n.getAccountId());
            sender.send(email,n.getSubject(),n.getBody());
            n.sent(email);
        } catch (RuntimeException ex) {
            n.failed();
            org.slf4j.LoggerFactory.getLogger(getClass()).warn("Envoi différé pour {}",id,ex);
        }
    }
    @Transactional(readOnly=true)
    public List<Response> list() {
        return repository.findAll().stream().map(com.krachelfahd.notification.dto.NotificationDtos::from).toList();
    }
    @Transactional(readOnly=true)
    public Response get(String id) { return com.krachelfahd.notification.dto.NotificationDtos.from(find(id)); }
    @Transactional
    public Response retry(String id) {
        Notification n=repository.findForUpdate(id).orElseThrow(() -> missing());
        n.retry();
        return com.krachelfahd.notification.dto.NotificationDtos.from(n);
    }
    private Notification find(String id) { return repository.findById(id).orElseThrow(() -> missing()); }
    private ResponseStatusException missing() { return new ResponseStatusException(HttpStatus.NOT_FOUND,"Notification introuvable"); }
}
