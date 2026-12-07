package tn.esprit.pharmap.candidature.integration;

import feign.FeignException;
import feign.Response;
import feign.codec.ErrorDecoder;
import org.springframework.stereotype.Component;
import tn.esprit.pharmap.candidature.service.CandidatErrors;

import java.net.URI;

@Component
public class CandidatureFeignErrorDecoder implements ErrorDecoder {

    private final ErrorDecoder delegate = new ErrorDecoder.Default();

    @Override
    public Exception decode(String methodKey, Response response) {
        String service = serviceFor(methodKey);
        if (service == null) {
            return delegate.decode(methodKey, response);
        }

        long resourceId;
        try {
            String path = URI.create(response.request().url()).getPath();
            resourceId = Long.parseLong(path.substring(path.lastIndexOf('/') + 1));
        } catch (IllegalArgumentException exception) {
            return new CandidatErrors.InvalidRemoteResponse(service, exception);
        }

        if (response.status() == 404) {
            return service.equals("JOB")
                    ? new CandidatErrors.JobNotFound(resourceId)
                    : new CandidatErrors.CandidatNotFound(resourceId);
        }
        if (response.status() == 409 && service.equals("JOB")) {
            return new CandidatErrors.JobUnavailable(resourceId);
        }
        if (response.status() >= 500) {
            return new CandidatErrors.DependencyUnavailable(
                    service, FeignException.errorStatus(methodKey, response));
        }
        return new CandidatErrors.InvalidRemoteResponse(
                service, FeignException.errorStatus(methodKey, response));
    }

    private String serviceFor(String methodKey) {
        if (methodKey.contains("CandidatClient#")) {
            return "CANDIDAT";
        }
        if (methodKey.contains("JobClient#")) {
            return "JOB";
        }
        return null;
    }
}
