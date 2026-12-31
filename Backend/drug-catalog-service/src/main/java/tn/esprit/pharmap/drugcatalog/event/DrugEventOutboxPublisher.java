package tn.esprit.pharmap.drugcatalog.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.AmqpIOException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.pharmap.drugcatalog.entity.OutboxEvent;
import tn.esprit.pharmap.drugcatalog.repository.OutboxEventRepository;
import tn.esprit.pharmap.drugcatalog.security.OutboxTokenCipher;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "pharmap.messaging.outbox.enabled", havingValue = "true", matchIfMissing = true)
public class DrugEventOutboxPublisher {

    private static final String EXCHANGE = "pharmap.events";

    private final OutboxEventRepository outboxEventRepository;
    private final RabbitTemplate rabbitTemplate;
    private final OutboxTokenCipher outboxTokenCipher;

    @Scheduled(fixedDelayString = "${pharmap.messaging.outbox.poll-interval:1000}")
    @Transactional
    public void publishPendingEvents() {
        for (OutboxEvent event : outboxEventRepository.findPendingEvents(
                org.springframework.data.domain.PageRequest.of(0, 25))) {
            try {
                var messageBuilder = MessageBuilder.withBody(
                                event.getPayload().getBytes(StandardCharsets.UTF_8))
                        .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                        .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                        .setMessageId(event.getId());
                if (event.getEncryptedAuthorizationToken() != null) {
                    Instant tokenExpiresAt = event.getAuthorizationTokenExpiresAt();
                    if (tokenExpiresAt != null && tokenExpiresAt.isAfter(Instant.now())) {
                        messageBuilder.setHeader("Authorization", "Bearer "
                                + outboxTokenCipher.decrypt(event.getEncryptedAuthorizationToken(), event.getId()));
                    } else {
                        log.warn("Caller token for outbox event {} expired or had no expiry; publishing without it",
                                event.getId());
                        event.setEncryptedAuthorizationToken(null);
                        event.setAuthorizationTokenExpiresAt(null);
                    }
                }
                Message message = messageBuilder.build();
                CorrelationData correlationData = new CorrelationData(event.getId());
                rabbitTemplate.send(EXCHANGE, event.getRoutingKey(), message, correlationData);
                CorrelationData.Confirm confirm = correlationData.getFuture().get(5, TimeUnit.SECONDS);
                if (!confirm.isAck()) {
                    throw new AmqpIOException(new IOException("RabbitMQ rejected event: " + confirm.getReason()));
                }
                if (correlationData.getReturned() != null) {
                    throw new AmqpIOException(new IOException(
                            "RabbitMQ could not route event " + event.getId()
                                    + " (reply code " + correlationData.getReturned().getReplyCode() + ")"));
                }
                event.setPublishedAt(Instant.now());
                event.setLastError(null);
                event.setEncryptedAuthorizationToken(null);
                event.setAuthorizationTokenExpiresAt(null);
                outboxEventRepository.save(event);
            } catch (OutboxTokenCipher.TokenEncryptionException exception) {
                recordFailure(event, exception);
            } catch (AmqpException exception) {
                recordFailure(event, exception);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                recordFailure(event, exception);
                return;
            } catch (ExecutionException | TimeoutException exception) {
                recordFailure(event, exception);
            }
        }
    }

    private void recordFailure(OutboxEvent event, Exception exception) {
        event.setAttemptCount(event.getAttemptCount() + 1);
        String error = exception.getMessage() == null
                ? exception.getClass().getSimpleName()
                : exception.getMessage();
        event.setLastError(error.substring(0, Math.min(error.length(), 1000)));
        outboxEventRepository.save(event);
        log.error("Could not publish outbox event {} (attempt {}); it will be retried",
                event.getId(), event.getAttemptCount(), exception);
    }
}
