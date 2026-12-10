package tn.esprit.pharmap.gateway;

import java.net.URI;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.filter.ReactiveLoadBalancerClientFilter;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Ajoute l'en-tête de réponse X-Pharmap-Instance (hôte:port de l'instance choisie par le
 * load balancer). Dans Postman on voit ainsi quelle instance a répondu : utile pour montrer
 * l'algorithme aléatoire et l'algorithme par hachage.
 */
@Component
public class InstanceHeaderFilter implements GlobalFilter, Ordered {

    static final String HEADER = "X-Pharmap-Instance";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        URI target = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_REQUEST_URL_ATTR);
        if (target != null && target.getPort() > 0) {
            exchange.getResponse().beforeCommit(() -> {
                exchange.getResponse().getHeaders().set(HEADER, target.getHost() + ":" + target.getPort());
                return Mono.empty();
            });
        }
        return chain.filter(exchange);
    }

    @Override
    public int getOrder() {
        // juste après le filtre qui remplace lb://service par l'adresse de l'instance
        return ReactiveLoadBalancerClientFilter.LOAD_BALANCER_CLIENT_FILTER_ORDER + 1;
    }
}
