package tn.esprit.pharmap.pharmacy.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import tn.esprit.pharmap.pharmacy.config.RabbitConfig;

/**
 * Sends {@link DutyChangedEvent}s to RabbitMQ once the database transaction has committed,
 * so a rolled-back change is never announced.
 * <p>
 * Delivery is best effort: if the broker is unreachable the failure is logged and the
 * (already committed) request still succeeds. Duty notifications are informative, so losing one
 * is preferable to refusing a pharmacist's update.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DutyEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDutyChanged(DutyChangedEvent event) {
        try {
            rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.DUTY_CHANGED_KEY, event);
            log.info("Published {} for pharmacy {}", RabbitConfig.DUTY_CHANGED_KEY, event.pharmacyId());
        } catch (RuntimeException ex) {
            log.warn("Could not publish {} for pharmacy {} (broker unavailable?): {}",
                    RabbitConfig.DUTY_CHANGED_KEY, event.pharmacyId(), ex.getMessage());
        }
    }
}
