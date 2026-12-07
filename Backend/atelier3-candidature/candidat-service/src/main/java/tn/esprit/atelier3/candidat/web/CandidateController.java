package tn.esprit.atelier3.candidat.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/mic1/candidates")
@Tag(name = "Candidates")
public class CandidateController {

    private static final Map<Long, CandidateData> CANDIDATES = Map.of(
            1L, new CandidateData("Amira", "Ben Salem", "amira@example.com"),
            2L, new CandidateData("Youssef", "Trabelsi", "youssef@example.com"));

    private final int servicePort;

    public CandidateController(@Value("${server.port}") int servicePort) {
        this.servicePort = servicePort;
    }

    @GetMapping("/{id}")
    @Operation(summary = "Find a candidate by id")
    public CandidateResponse getById(@PathVariable Long id) {
        CandidateData candidate = CANDIDATES.get(id);
        if (candidate == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Candidate " + id + " not found");
        }
        return new CandidateResponse(id, candidate.firstName(), candidate.lastName(), candidate.email(), servicePort);
    }

    private record CandidateData(String firstName, String lastName, String email) {
    }
}
