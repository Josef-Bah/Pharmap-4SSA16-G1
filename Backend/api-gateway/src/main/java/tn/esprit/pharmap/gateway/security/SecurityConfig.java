package tn.esprit.pharmap.gateway.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.web.server.SecurityWebFilterChain;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Premier contrôle : la Gateway refuse tout appel non public sans jeton Keycloak valide.
 * L'en-tête Authorization est ensuite transmis tel quel au microservice, qui vérifie les droits fins.
 * <p>
 * La Gateway est réactive (WebFlux) : sa configuration diffère de celle des services servlet.
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    private static final String[] REFERENCES = {"/api/pharmacies/**", "/api/drugs/**", "/api/categories/**"};

    @Bean
    SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .authorizeExchange(exchange -> exchange
                        // Requête préalable CORS du navigateur : elle ne porte jamais de jeton
                        .pathMatchers(HttpMethod.OPTIONS).permitAll()
                        .pathMatchers("/", "/swagger-ui.html", "/swagger-ui/**", "/webjars/**", "/v3/api-docs/**").permitAll()
                        .pathMatchers("/actuator/health/**", "/actuator/info").permitAll()
                        .pathMatchers("/actuator/**").hasRole("ADMIN")
                        // Lectures publiques
                        .pathMatchers(HttpMethod.GET, REFERENCES).permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/stocks").permitAll()
                        .pathMatchers(HttpMethod.POST, "/api/stocks/check-availability").permitAll()
                        // pharmacy-service et drug-catalog-service n'ont pas encore leur propre contrôle ici
                        .pathMatchers(REFERENCES).hasRole("ADMIN")
                        .anyExchange().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(
                        new ReactiveJwtAuthenticationConverterAdapter(jwtAuthenticationConverter()))))
                .build();
    }

    private static JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(SecurityConfig::realmRoles);
        return converter;
    }

    /** Rôles Keycloak ({@code realm_access.roles}) vers rôles Spring : ADMIN devient ROLE_ADMIN. */
    static Collection<GrantedAuthority> realmRoles(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        if (realmAccess == null || !(realmAccess.get("roles") instanceof Collection<?> roles)) {
            return List.of();
        }
        return roles.stream()
                .<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
    }
}
