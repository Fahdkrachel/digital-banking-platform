package com.krachelfahd.notification.service;

import com.krachelfahd.notification.model.NotificationStatus;
import com.krachelfahd.notification.model.Notification;
import com.krachelfahd.notification.repository.NotificationRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class NotificationWorker {
    private final NotificationRepository repository;
    private final NotificationService service;
    public NotificationWorker(NotificationRepository repository,NotificationService service) {
        this.repository=repository; this.service=service;
    }
    @Scheduled(fixedDelayString="${notification.delivery-delay-ms:10000}")
    public void deliver() {
        for (Notification n:repository.findTop50ByStatusOrderByCreatedAtAsc(NotificationStatus.PENDING)) {
            try { service.deliver(n.getId()); }
            catch (RuntimeException ex) {
                org.slf4j.LoggerFactory.getLogger(getClass()).warn("Traitement différé pour {}",n.getId());
            }
        }
    }
}
