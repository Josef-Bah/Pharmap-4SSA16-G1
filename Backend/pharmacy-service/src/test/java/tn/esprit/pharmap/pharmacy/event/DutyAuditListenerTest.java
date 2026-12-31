package tn.esprit.pharmap.pharmacy.event;

import com.rabbitmq.client.Channel;
import com.rabbitmq.client.impl.LongStringHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.listener.AbstractMessageListenerContainer;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.amqp.rabbit.listener.api.ChannelAwareMessageListener;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Delivers messages through Spring's own listener adapter, as the broker does, but without a broker. */
@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class DutyAuditListenerTest {

    /** Real tokens are longer than 1024 bytes, the size from which RabbitMQ delivers a LongString. */
    private static final String LONG_TOKEN = "x".repeat(1500);

    @Autowired
    private RabbitListenerEndpointRegistry registry;
    @Autowired
    private MessageConverter converter;
    @MockitoBean
    private JwtDecoder decoder;

    @Test
    void namesTheAuthorOnlyWhenTheTokenIsValid(CapturedOutput output) throws Exception {
        when(decoder.decode(LONG_TOKEN)).thenReturn(Jwt.withTokenValue(LONG_TOKEN).header("alg", "RS256")
                .claim("preferred_username", "leila").build());
        when(decoder.decode("expired")).thenThrow(new BadJwtException("Jwt expired"));

        deliver(LongStringHelper.asLongString("Bearer " + LONG_TOKEN));
        deliver("Bearer expired");
        deliver(null);

        assertThat(output).contains("by leila", "by unverified (Jwt expired)", "by unknown (no token)");
    }

    private void deliver(Object authorization) throws Exception {
        Message message = converter.toMessage(new DutyChangedEvent(DutyChangedEvent.Action.ADDED, 1L, "Lafayette",
                "Tunis", LocalDate.of(2030, 1, 1), LocalDate.of(2030, 1, 7), Instant.now()), new MessageProperties());
        if (authorization != null) {
            message.getMessageProperties().setHeader(HttpHeaders.AUTHORIZATION, authorization);
        }
        var container = (AbstractMessageListenerContainer) registry.getListenerContainers().iterator().next();
        ((ChannelAwareMessageListener) container.getMessageListener()).onMessage(message, mock(Channel.class));
    }
}
