package tn.esprit.pharmap.gateway.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.context.annotation.Configuration;
import tn.esprit.pharmap.loadbalancer.PharmacyLoadBalancerConfig;

/** LB_STRATEGY=random : choix aléatoire de l'instance de pharmacy-service. Sinon, round robin (défaut de Spring). */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "pharmap.load-balancing.strategy", havingValue = "random")
@LoadBalancerClient(name = "pharmacy-service", configuration = PharmacyLoadBalancerConfig.class)
public class RandomLoadBalancing {
}
