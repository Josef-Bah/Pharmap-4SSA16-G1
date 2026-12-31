package tn.esprit.pharmap.gateway.security;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.web.server.SecurityWebFilterChain;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityWebFilterChain securityWebFilterChain(
            ServerHttpSecurity http,
            JwtAuthenticationConverter jwtAuthenticationConverter) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .authorizeExchange(authorize -> authorize
                        .pathMatchers("/actuator/health/**", "/actuator/info", "/swagger-ui.html",
                                "/swagger-ui/**", "/v3/api-docs/**",
                                "/pharmacy/v3/api-docs", "/drug-catalog/v3/api-docs",
                                "/stock/v3/api-docs", "/prescription/v3/api-docs",
                                "/reservation/v3/api-docs", "/notification/v3/api-docs").permitAll()
                        .pathMatchers(HttpMethod.DELETE, "/api/alerts/**").hasAnyRole("USER", "ADMIN")
                        .pathMatchers(HttpMethod.GET, "/api/alerts/**", "/api/notifications/me")
                                .hasRole("USER")
                        .pathMatchers(HttpMethod.POST, "/api/alerts", "/api/alerts/**").hasRole("USER")
                        .pathMatchers(HttpMethod.PATCH, "/api/notifications/**").hasRole("USER")
                        .pathMatchers(HttpMethod.POST, "/api/notifications").hasRole("ADMIN")
                        .pathMatchers(HttpMethod.POST, "/api/drugs/**", "/api/categories/**",
                                "/api/pharmacies/**")
                                .hasAnyRole("PHARMACIST", "ADMIN")
                        .pathMatchers(HttpMethod.PUT, "/api/pharmacies/**")
                                .hasAnyRole("PHARMACIST", "ADMIN")
                        .pathMatchers(HttpMethod.PATCH, "/api/pharmacies/**")
                                .hasAnyRole("PHARMACIST", "ADMIN")
                        .pathMatchers(HttpMethod.PUT, "/api/drugs/**", "/api/categories/**",
                                "/api/stocks/**")
                                .hasAnyRole("PHARMACIST", "ADMIN")
                        .pathMatchers(HttpMethod.PATCH, "/api/drugs/**", "/api/categories/**")
                                .hasAnyRole("PHARMACIST", "ADMIN")
                        .pathMatchers(HttpMethod.DELETE, "/api/**").hasRole("ADMIN")
                        .anyExchange().authenticated())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(
                                new ReactiveJwtAuthenticationConverterAdapter(jwtAuthenticationConverter))))
                .build();
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter scopes = new JwtGrantedAuthoritiesConverter();
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Collection<GrantedAuthority> authorities = new ArrayList<>(scopes.convert(jwt));
            Object realmAccessClaim = jwt.getClaim("realm_access");
            if (realmAccessClaim instanceof Map<?, ?> realmAccess
                    && realmAccess.get("roles") instanceof Collection<?> roles) {
                roles.stream()
                        .filter(String.class::isInstance)
                        .map(String.class::cast)
                        .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                        .forEach(authorities::add);
            }
            return authorities;
        });
        return converter;
    }

    @Bean
    OpenAPI openAPI() {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
