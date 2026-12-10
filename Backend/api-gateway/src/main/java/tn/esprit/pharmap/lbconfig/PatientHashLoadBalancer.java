package tn.esprit.pharmap.lbconfig;

import java.util.Comparator;
import java.util.List;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.loadbalancer.DefaultResponse;
import org.springframework.cloud.client.loadbalancer.EmptyResponse;
import org.springframework.cloud.client.loadbalancer.Request;
import org.springframework.cloud.client.loadbalancer.RequestDataContext;
import org.springframework.cloud.client.loadbalancer.Response;
import org.springframework.cloud.loadbalancer.core.NoopServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.core.ReactorServiceInstanceLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import reactor.core.publisher.Mono;

/**
 * Répartition par hachage (« sticky » par patient) : l'instance est choisie à partir de
 * l'en-tête X-Patient-Id. Le même patient arrive donc toujours sur la même instance de
 * prescription-service, tant que la liste des instances ne change pas ; deux patients
 * différents se répartissent sur les instances.
 * <p>
 * Ce n'est ni du round robin (qui tourne à chaque requête) ni de l'aléatoire.
 * Sans en-tête, la requête est hachée sur son chemin (/api/prescriptions/42 → toujours la même instance).
 */
public class PatientHashLoadBalancer implements ReactorServiceInstanceLoadBalancer {

    static final String PATIENT_HEADER = "X-Patient-Id";
    private static final Log log = LogFactory.getLog(PatientHashLoadBalancer.class);

    private final ObjectProvider<ServiceInstanceListSupplier> suppliers;
    private final String serviceId;

    public PatientHashLoadBalancer(ObjectProvider<ServiceInstanceListSupplier> suppliers, String serviceId) {
        this.suppliers = suppliers;
        this.serviceId = serviceId;
    }

    @Override
    public Mono<Response<ServiceInstance>> choose(Request request) {
        ServiceInstanceListSupplier supplier = suppliers.getIfAvailable(NoopServiceInstanceListSupplier::new);
        String key = keyOf(request);
        return supplier.get(request).next().map(instances -> pick(instances, key));
    }

    Response<ServiceInstance> pick(List<ServiceInstance> instances, String key) {
        if (instances == null || instances.isEmpty()) {
            log.warn("Aucune instance disponible pour " + serviceId);
            return new EmptyResponse();
        }
        // ordre stable des instances, sinon le même patient changerait d'instance d'un appel à l'autre
        List<ServiceInstance> sorted = instances.stream()
                .sorted(Comparator.comparing(i -> i.getHost() + ":" + i.getPort()))
                .toList();
        ServiceInstance chosen = sorted.get(Math.floorMod(key.hashCode(), sorted.size()));
        if (log.isDebugEnabled()) {
            log.debug(serviceId + " : clé '" + key + "' -> " + chosen.getHost() + ":" + chosen.getPort());
        }
        return new DefaultResponse(chosen);
    }

    static String keyOf(Request<?> request) {
        if (request != null && request.getContext() instanceof RequestDataContext context
                && context.getClientRequest() != null) {
            String patient = context.getClientRequest().getHeaders().getFirst(PATIENT_HEADER);
            if (patient != null && !patient.isBlank()) {
                return patient.trim();
            }
            return context.getClientRequest().getUrl().getPath();
        }
        return "";
    }
}
