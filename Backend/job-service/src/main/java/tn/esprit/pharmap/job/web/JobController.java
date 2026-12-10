package tn.esprit.pharmap.job.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.esprit.pharmap.job.domain.Job;
import tn.esprit.pharmap.job.messaging.JobNotificationPublisher;
import tn.esprit.pharmap.job.repository.JobRepository;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

import static org.springframework.http.HttpStatus.NOT_FOUND;

@RestController
@RequestMapping("/api/jobs")
@Tag(name = "Jobs", description = "Gestion des offres d'emploi")
public class JobController {

    private final JobRepository jobs;
    private final JobNotificationPublisher notifications;

    public JobController(JobRepository jobs, JobNotificationPublisher notifications) {
        this.jobs = jobs;
        this.notifications = notifications;
    }

    @GetMapping
    @Operation(summary = "Lister les offres d'emploi")
    public List<JobResponse> list() {
        return jobs.findAll().stream().map(JobResponse::from).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtenir une offre d'emploi par identifiant")
    public JobResponse get(@PathVariable long id) {
        return JobResponse.from(find(id));
    }

    @PostMapping
    @Operation(summary = "Créer une offre d'emploi")
    public ResponseEntity<JobResponse> create(@Valid @RequestBody JobRequest request) {
        Job saved = jobs.save(new Job(request.name(), request.description(), request.available(), request.date()));
        notifications.publishNewJob(saved.getName());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(saved.getId()).toUri();
        return ResponseEntity.created(location).body(JobResponse.from(saved));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier une offre d'emploi")
    public JobResponse update(@PathVariable long id, @Valid @RequestBody JobRequest request) {
        Job job = find(id);
        job.update(request.name(), request.description(), request.available(), request.date());
        return JobResponse.from(jobs.save(job));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Supprimer une offre d'emploi")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        jobs.delete(find(id));
        return ResponseEntity.noContent().build();
    }

    private Job find(long id) {
        return jobs.findById(id).orElseThrow(() ->
                new ResponseStatusException(NOT_FOUND, "Offre d'emploi introuvable"));
    }

    public record JobRequest(
            @NotBlank @Size(max = 150) String name,
            @NotBlank @Size(max = 4000) String description,
            @NotNull Boolean available,
            @NotNull LocalDate date) {
    }

    public record JobResponse(Long id, String name, String description, boolean available, LocalDate date) {
        static JobResponse from(Job job) {
            return new JobResponse(job.getId(), job.getName(), job.getDescription(), job.isAvailable(), job.getDate());
        }
    }
}
