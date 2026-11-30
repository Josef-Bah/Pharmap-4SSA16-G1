package tn.esprit.pharmap.gateway.loadbalancer;

import java.net.URI;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Mono;

@Component
public class LeastActiveRequestCompletionFilter implements GlobalFilter, Ordered {

	private static final String SERVICE_ID = "pharmacy-service";
	private final LeastActiveRequestTracker tracker;

	public LeastActiveRequestCompletionFilter(LeastActiveRequestTracker tracker) {
		this.tracker = tracker;
	}

	@Override
	public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
		Route route = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
		URI requestUrl = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_REQUEST_URL_ATTR);
		if (route == null
				|| !"lb".equals(route.getUri().getScheme())
				|| !SERVICE_ID.equals(route.getUri().getHost())
				|| requestUrl == null
				|| requestUrl.getHost() == null) {
			return chain.filter(exchange);
		}

		String instanceKey = LeastActiveRequestTracker.key(requestUrl.getHost(), requestUrl.getPort());
		return chain.filter(exchange).doFinally(signal -> tracker.release(instanceKey));
	}

	@Override
	public int getOrder() {
		return Ordered.LOWEST_PRECEDENCE;
	}
}
