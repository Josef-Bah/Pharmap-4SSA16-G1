package tn.esprit.pharmap.lbconfig;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.loadbalancer.DefaultResponse;
import org.springframework.cloud.client.loadbalancer.EmptyResponse;
import org.springframework.cloud.client.loadbalancer.Request;
import org.springframework.cloud.client.loadbalancer.Response;
import org.springframework.cloud.loadbalancer.core.ReactorServiceInstanceLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;

import reactor.core.publisher.Mono;
import tn.esprit.pharmap.gateway.loadbalancer.LeastActiveRequestTracker;

public class LeastActiveLoadBalancer implements ReactorServiceInstanceLoadBalancer {

	private static final Logger logger = LoggerFactory.getLogger(LeastActiveLoadBalancer.class);

	private final ObjectProvider<ServiceInstanceListSupplier> serviceInstanceListSupplierProvider;
	private final String serviceId;
	private final LeastActiveRequestTracker tracker;

	public LeastActiveLoadBalancer(
			ObjectProvider<ServiceInstanceListSupplier> serviceInstanceListSupplierProvider,
			String serviceId,
			LeastActiveRequestTracker tracker) {
		this.serviceInstanceListSupplierProvider = serviceInstanceListSupplierProvider;
		this.serviceId = serviceId;
		this.tracker = tracker;
	}

	@Override
	public Mono<Response<ServiceInstance>> choose(Request request) {
		ServiceInstanceListSupplier supplier = serviceInstanceListSupplierProvider.getIfAvailable();
		if (supplier == null) {
			return Mono.just(new EmptyResponse());
		}

		return supplier.get(request)
				.next()
				.map(instances -> {
					if (instances.isEmpty()) {
						return new EmptyResponse();
					}

					ServiceInstance selected = tracker.acquire(instances);
					logger.info("Least-active load balancer selected {}:{} for {} ({} active request(s))",
							selected.getHost(),
							selected.getPort(),
							serviceId,
							tracker.activeRequests(selected));
					return new DefaultResponse(selected);
				})
				.defaultIfEmpty(new EmptyResponse());
	}
}
