package tn.esprit.pharmap.stock.messaging;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import tn.esprit.pharmap.stock.domain.HoldStatus;
import tn.esprit.pharmap.stock.security.BearerTokens;
import tn.esprit.pharmap.stock.security.TestTokens;
import tn.esprit.pharmap.stock.service.StockService;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Jeton reçu dans un message RabbitMQ : mêmes vérifications que pour une requête HTTP. */
class ReservationEventsListenerTest {

    private final StockService stock = mock(StockService.class);
    private final JwtDecoder decoder = mock(JwtDecoder.class);
    private final AtomicReference<String> tokenSeenByTheService = new AtomicReference<>();

    @BeforeEach
    void setUp() {
        when(decoder.decode("bon")).thenReturn(TestTokens.jwt("patient", null, "PATIENT"));
        when(decoder.decode("expire")).thenThrow(new BadJwtException("Jwt expired"));
        doAnswer(call -> {
            tokenSeenByTheService.set(BearerTokens.current().orElse(null));
            return null;
        }).when(stock).releaseFromEvent(anyLong(), any());
    }

    private ReservationEventsListener listener(boolean tokenRequired) {
        return new ReservationEventsListener(stock, JsonMapper.builder().build(), decoder, TestTokens.converter(), tokenRequired);
    }

    private static Message event(String routingKey, String authorization) {
        MessageProperties props = new MessageProperties();
        props.setReceivedRoutingKey(routingKey);
        if (authorization != null) {
            props.setHeader("Authorization", authorization);
        }
        return new Message("{\"reservationId\":7}".getBytes(StandardCharsets.UTF_8), props);
    }

    @Test
    void theUserOfAValidTokenIsActiveDuringTheTreatmentOnly() {
        listener(true).onReservationEvent(event("reservation.cancelled", "Bearer bon"));

        verify(stock).releaseFromEvent(7, HoldStatus.RELEASED);
        assertThat(tokenSeenByTheService.get()).isEqualTo("jeton-patient");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void anExpiredOrUnreadableTokenIsRejectedWithoutEndlessRedelivery() {
        assertThatThrownBy(() -> listener(false).onReservationEvent(event("reservation.cancelled", "Bearer expire")))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        assertThatThrownBy(() -> listener(false).onReservationEvent(event("reservation.cancelled", "n'importe quoi")))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        verify(stock, never()).releaseFromEvent(anyLong(), any());
    }

    @Test
    void aCancellationWithoutTokenIsRefusedOnlyWhenTheTokenIsRequired() {
        listener(false).onReservationEvent(event("reservation.cancelled", null));
        verify(stock).releaseFromEvent(7, HoldStatus.RELEASED);

        assertThatThrownBy(() -> listener(true).onReservationEvent(event("reservation.cancelled", null)))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }

    @Test
    void anExpiryComesFromTheSystemAndNeedsNoToken() {
        listener(true).onReservationEvent(event("reservation.expired", null));

        verify(stock).releaseFromEvent(7, HoldStatus.EXPIRED);
    }
}
