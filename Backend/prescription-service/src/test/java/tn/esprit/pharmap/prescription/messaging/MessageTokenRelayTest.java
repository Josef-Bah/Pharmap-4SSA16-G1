package tn.esprit.pharmap.prescription.messaging;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import tn.esprit.pharmap.prescription.security.TestTokens;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** Le jeton voyage dans les messages RabbitMQ : à la publication et à la consommation. */
class MessageTokenRelayTest {

    private final RabbitTemplate rabbit = mock(RabbitTemplate.class);
    private final RabbitEventPublisher publisher = new RabbitEventPublisher(rabbit);

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    private String publishedAuthorization() {
        publisher.publish("prescription.validated", "{}");
        ArgumentCaptor<Message> message = ArgumentCaptor.forClass(Message.class);
        verify(rabbit).send(eq("pharmap.events"), eq("prescription.validated"), message.capture());
        return message.getValue().getMessageProperties().getHeader("Authorization");
    }

    @Test
    void publishedMessagesCarryTheTokenOfTheUser() {
        SecurityContextHolder.getContext().setAuthentication(TestTokens.pharmacist(1));
        assertThat(publishedAuthorization()).isEqualTo("Bearer jeton-pharmacien-1");
    }

    @Test
    void scheduledTasksPublishWithoutToken() {
        assertThat(publishedAuthorization()).isNull();
    }

    @Test
    void aMessageIsHandledOnBehalfOfItsSender() {
        JwtDecoder decoder = token -> TestTokens.jwt("pharmacien-1", "PHARMACIST", 1L);
        AtomicReference<String> user = new AtomicReference<>();

        boolean handled = new MessageCaller(decoder).runAs("reservation.accepted", "Bearer abc",
                () -> user.set(SecurityContextHolder.getContext().getAuthentication().getName()));

        assertThat(handled).isTrue();
        assertThat(user.get()).isEqualTo("pharmacien-1");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void aForgedTokenIsRefused() {
        JwtDecoder decoder = token -> {
            throw new BadJwtException("signature invalide");
        };
        assertThat(new MessageCaller(decoder).runAs("reservation.accepted", "Bearer faux",
                () -> fail("le message ne doit pas être traité"))).isFalse();
    }

    @Test
    void aMessageWithoutTokenIsStillAccepted() {
        AtomicReference<Boolean> done = new AtomicReference<>(false);
        assertThat(new MessageCaller(mock(JwtDecoder.class)).runAs("reservation.accepted", null, () -> done.set(true))).isTrue();
        assertThat(done.get()).isTrue();
    }
}
