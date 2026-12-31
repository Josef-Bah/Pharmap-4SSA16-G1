package tn.esprit.pharmap.drugcatalog.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;
import tn.esprit.pharmap.drugcatalog.entity.OutboxEvent;

import java.util.List;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT event FROM OutboxEvent event WHERE event.publishedAt IS NULL ORDER BY event.occurredAt")
    List<OutboxEvent> findPendingEvents(org.springframework.data.domain.Pageable pageable);
}
