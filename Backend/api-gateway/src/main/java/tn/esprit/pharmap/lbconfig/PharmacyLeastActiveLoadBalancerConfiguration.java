package tn.esprit.pharmap.lbconfig;

import org.springframework.cloud.loadbalancer.core.ReactorServiceInstanceLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

import tn.esprit.pharmap.gateway.loadbalancer.LeastActiveRequestTracker;

public class PharmacyLeastActiveLoadBalancerConfiguration {

	@Bean
	ReactorServiceInstanceLoadBalancer pharmacyLeastActiveLoadBalancer(
			Environment environment,
			LoadBalancerClientFactory loadBalancerClientFactory,
			LeastActiveRequestTracker tracker) {
		String serviceId = LoadBalancerClientFactory.getName(environment);
		return new LeastActiveLoadBalancer(
				loadBalancerClientFactory.getLazyProvider(serviceId, ServiceInstanceListSupplier.class),
				serviceId,
				tracker);
	}
}
