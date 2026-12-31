package tn.esprit.pharmap.notification.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.pharmap.notification.model.Notification;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends MongoRepository<Notification, String> {

    List<Notification> findTop100ByRecipientInOrderByCreatedAtDesc(Collection<String> recipients);

    List<Notification> findTop100ByRecipientInAndReadFalseOrderByCreatedAtDesc(Collection<String> recipients);

    Optional<Notification> findByIdAndRecipientIn(String id, Collection<String> recipients);
}
