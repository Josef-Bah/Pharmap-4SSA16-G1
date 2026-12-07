package tn.esprit.atelier3.candidature.config;

import feign.codec.ErrorDecoder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.esprit.atelier3.candidature.exception.RemoteBadGatewayException;
import tn.esprit.atelier3.candidature.exception.RemoteResourceNotFoundException;
import tn.esprit.atelier3.candidature.exception.RemoteServiceUnavailableException;

@Configuration
public class FeignConfiguration {

    @Bean
    public ErrorDecoder errorDecoder() {
        return (methodKey, response) -> {
            String message = "Remote service returned HTTP " + response.status();
            if (response.status() == 404) {
                return new RemoteResourceNotFoundException(message);
            }
            if (response.status() >= 500) {
                return new RemoteServiceUnavailableException(message);
            }
            return new RemoteBadGatewayException(message);
        };
    }
}
