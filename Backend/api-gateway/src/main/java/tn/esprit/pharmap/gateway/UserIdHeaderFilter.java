package tn.esprit.pharmap.gateway;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Remplit l'en-tête X-Patient-Id avec l'identifiant Keycloak (claim sub) du jeton déjà validé.
 * <p>
 * Une valeur envoyée par le client est toujours effacée : personne ne peut se faire passer pour un autre patient.
 * L'en-tête sert à la répartition de charge par hachage (PatientHashLoadBalancer) ; les services encore non sécurisés
 * peuvent aussi s'y fier.
 */
@Component
public class UserIdHeaderFilter implements GlobalFilter, Ordered {

    static final String HEADER = "X-Patient-Id";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return exchange.getPrincipal()
                .ofType(JwtAuthenticationToken.class)
                .map(caller -> caller.getToken().getSubject())
                .defaultIfEmpty("")
                .flatMap(userId -> chain.filter(exchange.mutate().request(request -> request.headers(headers -> {
                    headers.remove(HEADER);
                    if (!userId.isEmpty()) {
                        headers.set(HEADER, userId);
                    }
                })).build()));
    }

    /** Avant le choix de l'instance par le load balancer. */
    @Override
    public int getOrder() {
        return 0;
    }
}
