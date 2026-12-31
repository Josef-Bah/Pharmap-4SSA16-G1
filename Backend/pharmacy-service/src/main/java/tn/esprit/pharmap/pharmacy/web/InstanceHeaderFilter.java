package tn.esprit.pharmap.pharmacy.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/** Tells which instance answered ({@code X-Served-By}), to observe the load balancing behind the gateway. */
@Component
public class InstanceHeaderFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Served-By";

    private final String instanceId;

    public InstanceHeaderFilter(@Value("${pharmap.instance-id}") String instanceId) {
        this.instanceId = instanceId;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader(HEADER, instanceId);
        chain.doFilter(request, response);
    }
}
