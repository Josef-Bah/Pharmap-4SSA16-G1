package tn.esprit.pharmap.notification.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tn.esprit.pharmap.notification.exception.NotFoundException;
import tn.esprit.pharmap.notification.model.EventLog;
import tn.esprit.pharmap.notification.model.Notification;
import tn.esprit.pharmap.notification.repository.EventLogRepository;
import tn.esprit.pharmap.notification.repository.NotificationRepository;

import java.util.List;

/** Reads the inbox of a caller, who only ever sees what is addressed to them. */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notifications;
    private final EventLogRepository eventLog;

    public List<Notification> list(List<String> recipients, boolean unreadOnly) {
        return unreadOnly ? notifications.findTop100ByRecipientInAndReadFalseOrderByCreatedAtDesc(recipients)
                : notifications.findTop100ByRecipientInOrderByCreatedAtDesc(recipients);
    }

    public Notification markRead(List<String> recipients, String id) {
        return notifications.save(find(recipients, id).markRead());
    }

    public void delete(List<String> recipients, String id) {
        notifications.delete(find(recipients, id));
    }

    public List<EventLog> recentEvents() {
        return eventLog.findTop50ByOrderByReceivedAtDesc();
    }

    private Notification find(List<String> recipients, String id) {
        return notifications.findByIdAndRecipientIn(id, recipients)
                .orElseThrow(() -> new NotFoundException("Notification", id));
    }
}
