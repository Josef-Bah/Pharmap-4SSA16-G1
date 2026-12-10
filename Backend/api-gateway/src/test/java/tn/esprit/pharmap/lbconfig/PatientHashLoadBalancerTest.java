package tn.esprit.pharmap.lbconfig;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.loadbalancer.Response;

class PatientHashLoadBalancerTest {

    private final PatientHashLoadBalancer balancer = new PatientHashLoadBalancer(null, "prescription-service");

    private final List<ServiceInstance> instances = List.of(
            new DefaultServiceInstance("prescription-service:8094", "prescription-service", "localhost", 8094, false),
            new DefaultServiceInstance("prescription-service:8084", "prescription-service", "localhost", 8084, false));

    @Test
    void samePatientAlwaysGoesToSameInstance() {
        int first = balancer.pick(instances, "patient-dhia").getServer().getPort();
        for (int i = 0; i < 20; i++) {
            assertThat(balancer.pick(instances, "patient-dhia").getServer().getPort()).isEqualTo(first);
        }
    }

    @Test
    void choiceDoesNotDependOnTheOrderEurekaReturns() {
        int a = balancer.pick(instances, "patient-sana").getServer().getPort();
        int b = balancer.pick(List.of(instances.get(1), instances.get(0)), "patient-sana").getServer().getPort();
        assertThat(a).isEqualTo(b);
    }

    @Test
    void differentPatientsAreSpreadOverInstances() {
        Set<Integer> ports = new HashSet<>();
        for (int i = 0; i < 50; i++) {
            ports.add(balancer.pick(instances, "patient-" + i).getServer().getPort());
        }
        assertThat(ports).containsExactlyInAnyOrder(8084, 8094);
    }

    @Test
    void noInstanceGivesEmptyResponse() {
        Response<ServiceInstance> response = balancer.pick(List.of(), "patient-dhia");
        assertThat(response.hasServer()).isFalse();
    }
}
