package tn.esprit.pharmap.reservation.config;

import feign.RequestInterceptor;
import org.springframework.boot.amqp.autoconfigure.RabbitTemplateCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Optional;

/** Transmet le jeton de l'utilisateur aux appels OpenFeign et aux messages RabbitMQ. */
@Configuration
public class TokenRelayConfig {

	@Bean
	RequestInterceptor bearerTokenInterceptor() {
		return request -> authorization().ifPresent(value -> request.header(HttpHeaders.AUTHORIZATION, value));
	}

	@Bean
	RabbitTemplateCustomizer tokenRelay() {
		return template -> template.addBeforePublishPostProcessors(message -> {
			authorization().ifPresent(value ->
				message.getMessageProperties().setHeader(HttpHeaders.AUTHORIZATION, value));
			return message;
		});
	}

	private static Optional<String> authorization() {
		return SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken caller
			? Optional.of("Bearer " + caller.getToken().getTokenValue())
			: Optional.empty();
	}
}
