package tn.esprit.pharmap.loadbalancer;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.loadbalancer.DefaultResponse;
import org.springframework.cloud.client.loadbalancer.EmptyResponse;
import org.springframework.cloud.client.loadbalancer.Request;
import org.springframework.cloud.client.loadbalancer.Response;
import org.springframework.cloud.loadbalancer.core.ReactorServiceInstanceLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import reactor.core.publisher.Mono;

import java.util.Comparator;
import java.util.List;

public class PriorityServiceInstanceLoadBalancer implements ReactorServiceInstanceLoadBalancer {

    private static final String PRIORITY_METADATA_KEY = "priority";

    private final ObjectProvider<ServiceInstanceListSupplier> supplierProvider;

    public PriorityServiceInstanceLoadBalancer(
            ObjectProvider<ServiceInstanceListSupplier> supplierProvider) {
        this.supplierProvider = supplierProvider;
    }

    @Override
    public Mono<Response<ServiceInstance>> choose(Request request) {
        return supplierProvider.getObject()
                .get(request)
                .next()
                .map(this::selectLowestPriority)
                .defaultIfEmpty(new EmptyResponse());
    }

    private Response<ServiceInstance> selectLowestPriority(List<ServiceInstance> instances) {
        return instances.stream()
                .min(Comparator.comparingInt(this::priority)
                        .thenComparing(instance -> instance.getUri().toString()))
                .<Response<ServiceInstance>>map(DefaultResponse::new)
                .orElseGet(EmptyResponse::new);
    }

    private int priority(ServiceInstance instance) {
        String value = instance.getMetadata().get(PRIORITY_METADATA_KEY);
        return value == null ? Integer.MAX_VALUE : Integer.parseInt(value);
    }
}
