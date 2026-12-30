package tn.esprit.pharmap.pharmacy.security;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * Copies the caller's token into the {@code Authorization} header of each RabbitMQ message, so that the
 * consumer knows on whose behalf the event was sent. The consumer must validate it like any other token,
 * and must expect it to have expired if the message waited in the queue.
 */
public class TokenRelayPostProcessor implements MessagePostProcessor {

    @Override
    public Message postProcessMessage(Message message) {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken caller) {
            message.getMessageProperties()
                    .setHeader(HttpHeaders.AUTHORIZATION, "Bearer " + caller.getToken().getTokenValue());
        }
        return message;
    }
}
