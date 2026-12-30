package tn.esprit.pharmap.stock.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Ajoute à chaque réponse le nom de l'instance qui l'a traitée (ex. {@code stock-service:8083}).
 * Rend visible la répartition de charge du Gateway quand plusieurs instances tournent.
 */
@Component
public class InstanceHeaderFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Stock-Instance";

    private final String instanceId;

    public InstanceHeaderFilter(
            @Value("${eureka.instance.instance-id:${spring.application.name}:${server.port}}") String instanceId) {
        this.instanceId = instanceId;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader(HEADER, instanceId);
        chain.doFilter(request, response);
    }
}
