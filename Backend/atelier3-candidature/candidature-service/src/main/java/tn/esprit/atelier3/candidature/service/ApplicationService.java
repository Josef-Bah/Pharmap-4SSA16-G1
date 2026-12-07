package tn.esprit.atelier3.candidature.service;

import feign.FeignException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.atelier3.candidature.client.CandidatClient;
import tn.esprit.atelier3.candidature.client.CandidateDto;
import tn.esprit.atelier3.candidature.client.JobClient;
import tn.esprit.atelier3.candidature.client.JobDto;
import tn.esprit.atelier3.candidature.exception.ApplicationNotFoundException;
import tn.esprit.atelier3.candidature.exception.BusinessConflictException;
import tn.esprit.atelier3.candidature.exception.InvalidApplicationDateException;
import tn.esprit.atelier3.candidature.exception.RemoteBadGatewayException;
import tn.esprit.atelier3.candidature.exception.RemoteResourceNotFoundException;
import tn.esprit.atelier3.candidature.exception.RemoteServiceUnavailableException;
import tn.esprit.atelier3.candidature.model.Application;
import tn.esprit.atelier3.candidature.repository.ApplicationRepository;
import tn.esprit.atelier3.candidature.web.dto.ApplicationDetailsResponse;
import tn.esprit.atelier3.candidature.web.dto.ApplicationSummaryResponse;
import tn.esprit.atelier3.candidature.web.dto.CreateApplicationRequest;
import tn.esprit.atelier3.candidature.web.dto.UpdateApplicationRequest;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
public class ApplicationService {

    private final ApplicationRepository repository;
    private final CandidatClient candidatClient;
    private final JobClient jobClient;
    private final Clock clock;

    public ApplicationService(ApplicationRepository repository, CandidatClient candidatClient,
                              JobClient jobClient, Clock clock) {
        this.repository = repository;
        this.candidatClient = candidatClient;
        this.jobClient = jobClient;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ApplicationSummaryResponse> list(Long candidateId, Long jobId) {
        List<Application> applications;
        if (candidateId != null && jobId != null) {
            applications = repository.findAllByCandidateIdAndJobIdOrderByIdAsc(candidateId, jobId);
        } else if (candidateId != null) {
            applications = repository.findAllByCandidateIdOrderByIdAsc(candidateId);
        } else if (jobId != null) {
            applications = repository.findAllByJobIdOrderByIdAsc(jobId);
        } else {
            applications = repository.findAllByOrderByIdAsc();
        }
        return applications.stream().map(ApplicationService::toSummary).toList();
    }

    @Transactional(readOnly = true)
    public ApplicationDetailsResponse get(Long id) {
        Application application = find(id);
        CandidateDto candidate = fetchCandidate(application.getCandidateId());
        JobDto job = fetchJob(application.getJobId());
        return new ApplicationDetailsResponse(application.getId(), application.getCandidateId(),
                application.getJobId(), application.getMotivation(), application.getApplicationDate(), candidate, job);
    }

    public ApplicationSummaryResponse create(CreateApplicationRequest request) {
        LocalDate applicationDate = request.applicationDate() == null
                ? LocalDate.now(clock)
                : request.applicationDate();
        validateApplicationDate(applicationDate);
        if (repository.existsByCandidateIdAndJobId(request.candidateId(), request.jobId())) {
            throw new BusinessConflictException("An application already exists for this candidate and job");
        }

        fetchCandidate(request.candidateId());
        JobDto job = fetchJob(request.jobId());
        if (!job.available()) {
            throw new BusinessConflictException("The job is not available");
        }

        Application application = new Application(request.candidateId(), request.jobId(),
                request.motivation().trim(), applicationDate);
        return toSummary(repository.save(application));
    }

    @Transactional
    public ApplicationSummaryResponse update(Long id, UpdateApplicationRequest request) {
        validateApplicationDate(request.applicationDate());
        Application application = find(id);
        application.setMotivation(request.motivation().trim());
        application.setApplicationDate(request.applicationDate());
        return toSummary(repository.save(application));
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(find(id));
    }

    private CandidateDto fetchCandidate(Long candidateId) {
        try {
            return candidatClient.getCandidate(candidateId);
        } catch (RemoteResourceNotFoundException | RemoteServiceUnavailableException
                 | RemoteBadGatewayException | FeignException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new RemoteServiceUnavailableException("Candidat service is unavailable");
        }
    }

    private JobDto fetchJob(Long jobId) {
        try {
            return jobClient.getJob(jobId);
        } catch (RemoteResourceNotFoundException | RemoteServiceUnavailableException
                 | RemoteBadGatewayException | FeignException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new RemoteServiceUnavailableException("Job service is unavailable");
        }
    }

    private Application find(Long id) {
        return repository.findById(id).orElseThrow(() -> new ApplicationNotFoundException(id));
    }

    private void validateApplicationDate(LocalDate date) {
        if (date.isAfter(LocalDate.now(clock))) {
            throw new InvalidApplicationDateException();
        }
    }

    private static ApplicationSummaryResponse toSummary(Application application) {
        return new ApplicationSummaryResponse(application.getId(), application.getCandidateId(),
                application.getJobId(), application.getMotivation(), application.getApplicationDate());
    }
}
