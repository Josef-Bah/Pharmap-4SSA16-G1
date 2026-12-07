package tn.esprit.atelier3.job.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/jobs")
@Tag(name = "Jobs")
public class JobController {

    private static final Map<Long, JobResponse> JOBS = Map.of(
            1L, new JobResponse(1L, "Java Developer", "Spring Boot microservices", true),
            2L, new JobResponse(2L, "QA Engineer", "Automated testing", false));

    @GetMapping("/{id}")
    @Operation(summary = "Find a job by id")
    public JobResponse getById(@PathVariable Long id) {
        JobResponse job = JOBS.get(id);
        if (job == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Job " + id + " not found");
        }
        return job;
    }
}
