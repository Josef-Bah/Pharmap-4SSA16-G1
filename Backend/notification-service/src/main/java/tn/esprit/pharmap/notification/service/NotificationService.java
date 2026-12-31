package tn.esprit.pharmap.notification.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.pharmap.notification.dto.NotificationRequest;
import tn.esprit.pharmap.notification.entity.Notification;
import tn.esprit.pharmap.notification.repository.NotificationRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public List<Notification> findByUser(String userId, boolean unreadOnly) {
        if (unreadOnly) {
            return notificationRepository.findByUserIdAndReadFalse(userId);
        }
        return notificationRepository.findByUserId(userId);
    }

    public Notification create(NotificationRequest req) {
        Notification notification = Notification.builder()
                .userId(req.userId())
                .type(req.type())
                .title(req.title())
                .message(req.message())
                .payload(req.payload())
                .build();
        Notification saved = notificationRepository.save(notification);
        log.info("Saved notification for user: {}, type: {}", req.userId(), req.type());
        return saved;
    }

    public Notification markAsRead(String id, String userId) {
        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
        if (!notification.getUserId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found");
        }
        notification.markRead();
        Notification saved = notificationRepository.save(notification);
        log.info("Notification marked as read: {}", id);
        return saved;
    }
}
