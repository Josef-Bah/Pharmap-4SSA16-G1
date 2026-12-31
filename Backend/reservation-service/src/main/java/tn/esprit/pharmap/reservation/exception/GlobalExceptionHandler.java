package tn.esprit.pharmap.reservation.exception;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(ApiException.class)
	public ResponseEntity<Map<String, Object>> handleApiException(ApiException exception,
																  HttpServletRequest request) {
		return body(exception.getStatus(), exception.getMessage(), request);
	}

	/** Disjoncteur ouvert : 503 immédiat, sans attendre le service en panne. */
	@ExceptionHandler(CallNotPermittedException.class)
	public ResponseEntity<Map<String, Object>> handleOpenCircuit(CallNotPermittedException exception,
																 HttpServletRequest request) {
		return body(HttpStatus.SERVICE_UNAVAILABLE, "Service momentanément indisponible, réessayez", request);
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException exception,
																 HttpServletRequest request) {
		String message = exception.getBindingResult().getFieldErrors().stream()
			.findFirst()
			.map(error -> error.getDefaultMessage())
			.orElse("Données invalides");
		return body(HttpStatus.BAD_REQUEST, message, request);
	}

	private ResponseEntity<Map<String, Object>> body(HttpStatus status, String message,
													 HttpServletRequest request) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("timestamp", Instant.now());
		body.put("status", status.value());
		body.put("error", status.getReasonPhrase());
		body.put("message", message);
		body.put("path", request.getRequestURI());
		return ResponseEntity.status(status).body(body);
	}
}
