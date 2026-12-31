package tn.esprit.atelier3.candidature.config;

import feign.Request;
import feign.Response;
import org.junit.jupiter.api.Test;
import tn.esprit.atelier3.candidature.exception.RemoteBadGatewayException;
import tn.esprit.atelier3.candidature.exception.RemoteResourceNotFoundException;
import tn.esprit.atelier3.candidature.exception.RemoteServiceUnavailableException;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class FeignConfigurationTest {

    private final FeignConfiguration configuration = new FeignConfiguration();

    @Test
    void decodesRemoteNotFoundAsDomainNotFound() {
        Exception exception = configuration.errorDecoder().decode("candidate lookup", response(404));

        assertThat(exception).isInstanceOf(RemoteResourceNotFoundException.class);
    }

    @Test
    void decodesRemoteServerFailureAsServiceUnavailable() {
        Exception exception = configuration.errorDecoder().decode("job lookup", response(503));

        assertThat(exception).isInstanceOf(RemoteServiceUnavailableException.class);
    }

    @Test
    void decodesUnexpectedRemoteClientFailureAsBadGateway() {
        Exception exception = configuration.errorDecoder().decode("job lookup", response(400));

        assertThat(exception).isInstanceOf(RemoteBadGatewayException.class);
    }

    private static Response response(int status) {
        Request request = Request.create(Request.HttpMethod.GET, "http://service/resource",
                Map.of(), null, StandardCharsets.UTF_8);
        return Response.builder().status(status).request(request).build();
    }
}
