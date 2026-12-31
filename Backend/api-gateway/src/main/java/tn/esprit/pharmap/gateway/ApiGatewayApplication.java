package tn.esprit.pharmap.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClients;
import tn.esprit.pharmap.lbconfig.PatientHashLoadBalancerConfiguration;
import tn.esprit.pharmap.lbconfig.RandomLoadBalancerConfiguration;

/**
 * Point d'entrée unique de Pharmap.
 * <p>
 * Répartition de charge (Spring Cloud LoadBalancer), un algorithme par microservice :
 * <ul>
 *   <li>drug-catalog-service : aléatoire (Random) ;</li>
 *   <li>prescription-service : hachage sur l'en-tête X-Patient-Id, rempli à partir du jeton par
 *       UserIdHeaderFilter (un patient est toujours servi par la même instance) ;</li>
 *   <li>les autres : round robin (algorithme par défaut).</li>
 * </ul>
 * Les classes de configuration sont dans tn.esprit.pharmap.lbconfig, hors du scan de composants :
 * sinon elles s'appliqueraient à tous les services.
 */
@SpringBootApplication
@LoadBalancerClients({
        @LoadBalancerClient(name = "drug-catalog-service", configuration = RandomLoadBalancerConfiguration.class),
        @LoadBalancerClient(name = "prescription-service", configuration = PatientHashLoadBalancerConfiguration.class)
})
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
