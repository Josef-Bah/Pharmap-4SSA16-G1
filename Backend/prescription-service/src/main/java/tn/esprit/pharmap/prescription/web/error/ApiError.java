package tn.esprit.pharmap.prescription.web.error;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.Map;

/** Format unique des erreurs : {@code { timestamp, status, error, message, path, details }}. */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ApiError(Instant timestamp, int status, String error, String message, String path,
                       Map<String, Object> details) {
}
