package tn.esprit.atelier3.candidature.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.esprit.atelier3.candidature.service.ApplicationService;
import tn.esprit.atelier3.candidature.web.dto.ApplicationDetailsResponse;
import tn.esprit.atelier3.candidature.web.dto.ApplicationDecisionRequest;
import tn.esprit.atelier3.candidature.web.dto.ApplicationSummaryResponse;
import tn.esprit.atelier3.candidature.web.dto.CreateApplicationRequest;
import tn.esprit.atelier3.candidature.web.dto.UpdateApplicationRequest;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/mic3/candidature/applications")
@Tag(name = "Applications")
public class ApplicationController {

    private final ApplicationService service;

    public ApplicationController(ApplicationService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "List applications, optionally filtered by candidateId and/or jobId")
    public List<ApplicationSummaryResponse> list(
            @RequestParam(required = false) Long candidateId,
            @RequestParam(required = false) Long jobId) {
        return service.list(candidateId, jobId);
    }

    @GetMapping("/candidate/{candidateId}")
    @Operation(summary = "List a candidate's applications after validating the candidate")
    public List<ApplicationSummaryResponse> forCandidate(@PathVariable Long candidateId) {
        return service.forCandidate(candidateId);
    }

    @GetMapping("/job/{jobId}")
    @Operation(summary = "List applications for a job after validating the job")
    public List<ApplicationSummaryResponse> forJob(@PathVariable Long jobId) {
        return service.forJob(jobId);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an application enriched with its candidate and job")
    public ApplicationDetailsResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @Operation(summary = "Create an application after validating the candidate and available job")
    public ResponseEntity<ApplicationSummaryResponse> create(@Valid @RequestBody CreateApplicationRequest request) {
        ApplicationSummaryResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an application's motivation and date")
    public ApplicationSummaryResponse update(@PathVariable Long id,
                                             @Valid @RequestBody UpdateApplicationRequest request) {
        return service.update(id, request);
    }

    @PatchMapping("/{id}/decision")
    @Operation(summary = "Accept or reject a pending application")
    public ApplicationSummaryResponse decide(@PathVariable Long id,
                                             @Valid @RequestBody ApplicationDecisionRequest request) {
        return service.decide(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an application")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
