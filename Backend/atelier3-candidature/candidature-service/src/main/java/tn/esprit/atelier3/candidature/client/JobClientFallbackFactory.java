package tn.esprit.atelier3.candidature.client;

import feign.codec.DecodeException;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import tn.esprit.atelier3.candidature.exception.RemoteBadGatewayException;
import tn.esprit.atelier3.candidature.exception.RemoteResourceNotFoundException;
import tn.esprit.atelier3.candidature.exception.RemoteServiceUnavailableException;

@Component
public class JobClientFallbackFactory implements FallbackFactory<JobClient> {

    @Override
    public JobClient create(Throwable cause) {
        return id -> {
            if (cause instanceof RemoteResourceNotFoundException notFound) {
                throw notFound;
            }
            if (cause instanceof RemoteBadGatewayException badGateway) {
                throw badGateway;
            }
            if (cause instanceof DecodeException decodeException) {
                throw decodeException;
            }
            throw new RemoteServiceUnavailableException("Job service is unavailable");
        };
    }
}
