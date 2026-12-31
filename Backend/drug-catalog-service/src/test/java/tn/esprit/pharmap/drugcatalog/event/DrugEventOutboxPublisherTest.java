package tn.esprit.pharmap.drugcatalog.event;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.domain.PageRequest;
import tn.esprit.pharmap.drugcatalog.entity.OutboxEvent;
import tn.esprit.pharmap.drugcatalog.repository.OutboxEventRepository;
import tn.esprit.pharmap.drugcatalog.security.OutboxTokenCipher;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DrugEventOutboxPublisherTest {

    private static final String KEY = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Test
    void forwardsOnlyAStillValidCallerTokenAndClearsItAfterBrokerConfirmation() {
        OutboxTokenCipher cipher = new OutboxTokenCipher(KEY);
        OutboxEvent event = OutboxEvent.builder()
                .id("event-1")
                .routingKey("drug.created")
                .payload("{}")
                .occurredAt(Instant.now())
                .attemptCount(0)
                .encryptedAuthorizationToken(cipher.encrypt("caller-token", "event-1"))
                .authorizationTokenExpiresAt(Instant.now().plusSeconds(120))
                .build();
        when(outboxEventRepository.findPendingEvents(any(PageRequest.class))).thenReturn(List.of(event));
        doAnswer(invocation -> {
            CorrelationData correlationData = invocation.getArgument(3);
            correlationData.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbitTemplate).send(eq("pharmap.events"), eq("drug.created"),
                any(Message.class), any(CorrelationData.class));

        new DrugEventOutboxPublisher(outboxEventRepository, rabbitTemplate, cipher).publishPendingEvents();

        ArgumentCaptor<Message> messageCaptor = ArgumentCaptor.forClass(Message.class);
        verify(rabbitTemplate).send(eq("pharmap.events"), eq("drug.created"),
                messageCaptor.capture(), any(CorrelationData.class));
        assertThat(messageCaptor.getValue().getMessageProperties().getHeaders().get("Authorization"))
                .isEqualTo("Bearer caller-token");
        assertThat(event.getPublishedAt()).isNotNull();
        assertThat(event.getEncryptedAuthorizationToken()).isNull();
        verify(outboxEventRepository).save(event);
    }

    @Test
    void expiredCallerTokenIsNotForwarded() {
        OutboxTokenCipher cipher = new OutboxTokenCipher(KEY);
        OutboxEvent event = OutboxEvent.builder()
                .id("event-2")
                .routingKey("drug.created")
                .payload("{}")
                .occurredAt(Instant.now())
                .attemptCount(0)
                .encryptedAuthorizationToken(cipher.encrypt("expired-token", "event-2"))
                .authorizationTokenExpiresAt(Instant.now().minusSeconds(1))
                .build();
        when(outboxEventRepository.findPendingEvents(any(PageRequest.class))).thenReturn(List.of(event));
        doAnswer(invocation -> {
            CorrelationData correlationData = invocation.getArgument(3);
            correlationData.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbitTemplate).send(eq("pharmap.events"), eq("drug.created"),
                any(Message.class), any(CorrelationData.class));

        new DrugEventOutboxPublisher(outboxEventRepository, rabbitTemplate, cipher).publishPendingEvents();

        ArgumentCaptor<Message> messageCaptor = ArgumentCaptor.forClass(Message.class);
        verify(rabbitTemplate).send(eq("pharmap.events"), eq("drug.created"),
                messageCaptor.capture(), any(CorrelationData.class));
        assertThat(messageCaptor.getValue().getMessageProperties().getHeaders())
                .doesNotContainKey("Authorization");
        assertThat(event.getEncryptedAuthorizationToken()).isNull();
    }
}
