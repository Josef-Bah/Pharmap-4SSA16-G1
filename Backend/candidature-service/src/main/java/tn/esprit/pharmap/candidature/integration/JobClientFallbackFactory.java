package tn.esprit.pharmap.candidature.integration;

import feign.codec.DecodeException;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import tn.esprit.pharmap.candidature.service.CandidatErrors;

@Component
public class JobClientFallbackFactory implements FallbackFactory<JobClient> {

    @Override
    public JobClient create(Throwable cause) {
        return jobId -> {
            CandidatErrors.CandidatureException domainFailure = findDomainFailure(cause);
            if (domainFailure != null) {
                throw domainFailure;
            }
            DecodeException decodeFailure = findDecodeFailure(cause);
            if (decodeFailure != null) {
                throw new CandidatErrors.InvalidRemoteResponse("JOB", decodeFailure);
            }
            throw new CandidatErrors.DependencyUnavailable("JOB", cause);
        };
    }

    private CandidatErrors.CandidatureException findDomainFailure(Throwable cause) {
        for (Throwable current = cause; current != null; current = current.getCause()) {
            if (current instanceof CandidatErrors.CandidatureException domainFailure) {
                return domainFailure;
            }
        }
        return null;
    }

    private DecodeException findDecodeFailure(Throwable cause) {
        for (Throwable current = cause; current != null; current = current.getCause()) {
            if (current instanceof DecodeException decodeFailure) {
                return decodeFailure;
            }
        }
        return null;
    }
}
