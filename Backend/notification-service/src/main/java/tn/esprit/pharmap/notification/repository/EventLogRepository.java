package tn.esprit.pharmap.notification.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.pharmap.notification.model.EventLog;

import java.util.List;

public interface EventLogRepository extends MongoRepository<EventLog, String> {

    List<EventLog> findTop50ByOrderByReceivedAtDesc();
}
