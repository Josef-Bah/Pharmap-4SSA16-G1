package tn.esprit.atelier3.candidature;

import org.junit.jupiter.api.Test;
import tn.esprit.atelier3.candidature.client.JobClient;
import tn.esprit.atelier3.candidature.client.JobClientFallbackFactory;
import tn.esprit.atelier3.candidature.exception.RemoteResourceNotFoundException;
import tn.esprit.atelier3.candidature.exception.RemoteServiceUnavailableException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JobClientFallbackFactoryTest {

    private final JobClientFallbackFactory factory = new JobClientFallbackFactory();

    @Test
    void reportsUnavailableJobServiceAs503DomainFailure() {
        JobClient fallback = factory.create(new IllegalStateException("connection refused"));

        assertThatThrownBy(() -> fallback.getJob(1L))
                .isInstanceOf(RemoteServiceUnavailableException.class)
                .hasMessage("Job service is unavailable");
    }

    @Test
    void preservesRemoteNotFoundInsteadOfMaskingItAsUnavailable() {
        RemoteResourceNotFoundException notFound = new RemoteResourceNotFoundException("Job not found");
        JobClient fallback = factory.create(notFound);

        assertThatThrownBy(() -> fallback.getJob(99L))
                .isSameAs(notFound);
    }
}
