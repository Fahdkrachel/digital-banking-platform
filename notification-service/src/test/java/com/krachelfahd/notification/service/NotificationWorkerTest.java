package com.krachelfahd.notification.service;

import com.krachelfahd.notification.model.Notification;
import com.krachelfahd.notification.model.NotificationStatus;
import com.krachelfahd.notification.repository.NotificationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationWorkerTest {

    @Mock
    private NotificationRepository repository;

    @Mock
    private NotificationService service;

    @InjectMocks
    private NotificationWorker worker;

    @Test
    void deliver_processesAllPendingNotifications() {
        Notification n1 = new Notification("N-1", "ACC-1", null, "S1", "B1");
        Notification n2 = new Notification("N-2", "ACC-2", null, "S2", "B2");
        when(repository.findTop50ByStatusOrderByCreatedAtAsc(NotificationStatus.PENDING))
                .thenReturn(List.of(n1, n2));

        worker.deliver();

        verify(service).deliver("N-1");
        verify(service).deliver("N-2");
    }

    @Test
    void deliver_continuesWhenOneNotificationThrows() {
        Notification n1 = new Notification("N-1", "ACC-1", null, "S1", "B1");
        Notification n2 = new Notification("N-2", "ACC-2", null, "S2", "B2");
        when(repository.findTop50ByStatusOrderByCreatedAtAsc(NotificationStatus.PENDING))
                .thenReturn(List.of(n1, n2));
        doThrow(new RuntimeException("Lock error")).when(service).deliver("N-1");

        worker.deliver();

        verify(service).deliver("N-1");
        verify(service).deliver("N-2");
    }

    @Test
    void deliver_doesNothingWhenQueueEmpty() {
        when(repository.findTop50ByStatusOrderByCreatedAtAsc(NotificationStatus.PENDING))
                .thenReturn(List.of());

        worker.deliver();

        verifyNoInteractions(service);
    }
}
