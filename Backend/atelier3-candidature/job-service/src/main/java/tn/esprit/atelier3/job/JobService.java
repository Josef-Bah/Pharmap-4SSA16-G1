package tn.esprit.atelier3.job;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.atelier3.job.model.Job;
import tn.esprit.atelier3.job.producer.JobProducer;
import tn.esprit.atelier3.job.repository.JobRepository;
import tn.esprit.atelier3.job.web.JobRequest;
import tn.esprit.atelier3.job.web.JobResponse;

import java.util.Map;

@Service
public class JobService {

    private static final Map<Long, JobResponse> SAMPLE_JOBS = Map.of(
            1L, new JobResponse(1L, "Java Developer", "Spring Boot microservices", true),
            2L, new JobResponse(2L, "QA Engineer", "Automated testing", false));

    private final JobRepository jobRepository;
    private final JobProducer jobProducer;

    public JobService(JobRepository jobRepository, JobProducer jobProducer) {
        this.jobRepository = jobRepository;
        this.jobProducer = jobProducer;
    }

    public JobResponse create(JobRequest request) {
        Job job = new Job();
        job.setName(request.name());
        job.setDescription(request.description());
        job.setAvailable(request.available());
        job.setDate(request.date());
        job.setCategoryId(request.categoryId());

        Job savedJob = jobRepository.save(job);
        String message = "Nouvelle offre disponible : " + savedJob.getName();
        jobProducer.envoyerNotification(message);
        return toResponse(savedJob);
    }

    public JobResponse findById(Long id) {
        return jobRepository.findById(id)
                .map(this::toResponse)
                .orElseGet(() -> {
                    JobResponse sampleJob = SAMPLE_JOBS.get(id);
                    if (sampleJob == null) {
                        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Job " + id + " not found");
                    }
                    return sampleJob;
                });
    }

    private JobResponse toResponse(Job job) {
        return new JobResponse(job.getId(), job.getName(), job.getDescription(), job.isAvailable());
    }
}
