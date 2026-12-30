package tn.esprit.pharmap.stock.web;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

/** Le nom de l'instance doit figurer dans chaque réponse (preuve du load balancing). */
class InstanceHeaderFilterTest {

    @Test
    void everyResponseNamesTheInstanceThatHandledIt() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        new InstanceHeaderFilter("stock-service:8087")
                .doFilter(new MockHttpServletRequest("GET", "/api/stocks"), response, chain);

        assertThat(response.getHeader(InstanceHeaderFilter.HEADER)).isEqualTo("stock-service:8087");
        assertThat(chain.getRequest()).isNotNull();
    }
}
