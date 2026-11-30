package tn.esprit.pharmap.gateway;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.cloud.gateway.route.RouteDefinition;
import org.springframework.cloud.gateway.route.RouteDefinitionLocator;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

@Component
public class StartupUrlsPrinter {

    private static final Logger log = LoggerFactory.getLogger(StartupUrlsPrinter.class);

    private final RouteDefinitionLocator routeLocator;
    private final Environment env;

    public StartupUrlsPrinter(RouteDefinitionLocator routeLocator, Environment env) {
        this.routeLocator = routeLocator;
        this.env = env;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void printUrls() {
        String port = env.getProperty("local.server.port", env.getProperty("server.port", "8085"));
        String base = "http://localhost:" + port;

        StringBuilder sb = new StringBuilder("\n\n================= PHARMAP - URLs =================\n");
        sb.append(String.format("%-20s %s%n", "Gateway", base));
        sb.append(String.format("%-20s %s/swagger-ui.html%n", "Swagger", base));
        sb.append(String.format("%-20s %s/actuator/gateway/routes%n", "Routes (actuator)", base));
        sb.append(String.format("%-20s %s/actuator/health%n", "Health", base));

        // Eureka : lu depuis la config (8763, 8764...)
        String zones = env.getProperty("eureka.client.service-url.defaultZone", "");
        int i = 1;
        for (String zone : zones.split(",")) {
            if (!zone.isBlank()) {
                sb.append(String.format("%-20s %s%n", "Eureka " + i++, zone.trim().replace("/eureka/", "")));
            }
        }
        sb.append(String.format("%-20s %s%n",
                "Config Server", env.getProperty("CONFIG_SERVER_URL", "http://localhost:8888")));

        // Toutes les routes déclarées dans le yml
        sb.append("\n---------------- Routes API (via gateway) ----------------\n");
        List<RouteDefinition> routes = routeLocator.getRouteDefinitions()
                .collectList().block(Duration.ofSeconds(5));
        if (routes != null) {
            for (RouteDefinition route : routes) {
                route.getPredicates().stream()
                        .filter(p -> p.getName().equals("Path"))
                        .flatMap(p -> p.getArgs().values().stream())
                        .flatMap(v -> List.of(v.split(",")).stream())
                        .forEach(path -> sb.append(String.format("%-24s %s%s   ->  %s%n",
                                route.getId(), base, path.trim().replace("/**", ""), route.getUri())));
            }
        }
        sb.append("==================================================\n");
        log.info(sb.toString());
    }
}