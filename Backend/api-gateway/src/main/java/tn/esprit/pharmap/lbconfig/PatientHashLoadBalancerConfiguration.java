package tn.esprit.pharmap.lbconfig;

import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.loadbalancer.core.ReactorLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

/**
 * Algorithme par hachage sur l'en-tête X-Patient-Id, utilisé pour prescription-service.
 */
public class PatientHashLoadBalancerConfiguration {

    @Bean
    ReactorLoadBalancer<ServiceInstance> patientHashLoadBalancer(Environment environment,
                                                                  LoadBalancerClientFactory factory) {
        String serviceId = environment.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);
        return new PatientHashLoadBalancer(
                factory.getLazyProvider(serviceId, ServiceInstanceListSupplier.class), serviceId);
    }
}
