package tn.esprit.pharmap.gateway;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

import java.util.Collection;
import java.util.List;
import java.util.Map;

@Configuration
@ConditionalOnProperty(name = "gateway.security.enabled", havingValue = "true")
public class GatewaySecurityConfig {

	@Bean
	public ReactiveJwtDecoder reactiveJwtDecoder(
		@Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}") String jwkSetUri,
		@Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String issuerUri) {
		NimbusReactiveJwtDecoder decoder =
			NimbusReactiveJwtDecoder.withJwkSetUri(jwkSetUri).build();
		OAuth2TokenValidator<Jwt> validator =
			JwtValidators.createDefaultWithIssuer(issuerUri);
		decoder.setJwtValidator(validator);
		return decoder;
	}

	@Bean
	public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
		http.authorizeExchange(exchange -> exchange
				.pathMatchers("/actuator/**", "/reservation-service/swagger-ui/**",
					"/reservation-service/swagger-ui.html",
					"/reservation-service/v3/api-docs/**").permitAll()
				.anyExchange().authenticated())
			.oauth2ResourceServer(oauth -> oauth.jwt(
				jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())));
		return http.build();
	}

	private ReactiveJwtAuthenticationConverterAdapter jwtAuthenticationConverter() {
		JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
		converter.setJwtGrantedAuthoritiesConverter(jwt -> {
			Object realmAccess = jwt.getClaims().get("realm_access");
			if (!(realmAccess instanceof Map<?, ?> access)) {
				return List.of();
			}
			Object roles = access.get("roles");
			if (!(roles instanceof Collection<?> values)) {
				return List.of();
			}
			return values.stream()
				.filter(String.class::isInstance)
				.map(String.class::cast)
				.map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
				.toList();
		});
		return new ReactiveJwtAuthenticationConverterAdapter(converter);
	}
}
