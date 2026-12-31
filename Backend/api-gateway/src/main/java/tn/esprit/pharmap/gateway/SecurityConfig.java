package tn.esprit.pharmap.gateway;

import java.util.Collection;
import java.util.List;
import java.util.Map;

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

/**
 * Premier contrôle, à l'entrée de Pharmap : la Gateway refuse (401) toute requête sans jeton Keycloak valide, sauf les
 * lectures publiques de Documentation/05-api-rest.md. L'en-tête Authorization est ensuite transmis tel quel au
 * microservice, qui vérifie lui-même les droits fins (mon ordonnance, ma pharmacie).
 * <p>
 * La Gateway est réactive (WebFlux) : elle utilise {@code SecurityWebFilterChain} et non {@code SecurityFilterChain}.
 * <p>
 * drug-catalog-service et stock-service n'ont pas encore leur propre contrôle : leurs règles de rôle sont donc
 * appliquées ici.
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .authorizeExchange(exchange -> exchange
                        // requêtes de contrôle CORS du navigateur : elles ne portent jamais de jeton
                        .pathMatchers(HttpMethod.OPTIONS).permitAll()
                        .pathMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**", "/webjars/**").permitAll()
                        .pathMatchers("/actuator/health/**", "/actuator/info").permitAll()
                        .pathMatchers("/actuator/**").hasRole("ADMIN")
                        .pathMatchers(HttpMethod.GET, "/api/pharmacies/**", "/api/drugs/**", "/api/categories/**",
                                "/api/stocks").permitAll()
                        .pathMatchers("/api/drugs/**", "/api/categories/**").hasRole("ADMIN")
                        .pathMatchers(HttpMethod.PUT, "/api/stocks/**").hasAnyRole("PHARMACIST", "ADMIN")
                        // tout le front compilé (index.html, .js, .css) est public ; l'API ne l'est pas
                        .pathMatchers("/api/**").authenticated()
                        .pathMatchers(HttpMethod.GET, "/**").permitAll()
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

    /** Rôles Keycloak (realm_access.roles) vers rôles Spring : ADMIN devient ROLE_ADMIN. */
    static Collection<GrantedAuthority> realmRoles(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        if (realmAccess == null || !(realmAccess.get("roles") instanceof Collection<?> roles)) {
            return List.of();
        }
        return roles.stream()
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
    }
}
