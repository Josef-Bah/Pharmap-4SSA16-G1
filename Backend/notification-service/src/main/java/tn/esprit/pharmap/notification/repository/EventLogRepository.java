package tn.esprit.pharmap.notification.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;
import tn.esprit.pharmap.notification.entity.EventLog;

@Repository
public interface EventLogRepository extends MongoRepository<EventLog, String> {
}
