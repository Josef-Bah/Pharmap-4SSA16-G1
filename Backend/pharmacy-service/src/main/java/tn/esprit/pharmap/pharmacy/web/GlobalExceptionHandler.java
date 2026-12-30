package tn.esprit.pharmap.pharmacy.web;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import tn.esprit.pharmap.pharmacy.exception.DuplicateLicenseException;
import tn.esprit.pharmap.pharmacy.exception.InvalidRequestException;
import tn.esprit.pharmap.pharmacy.exception.ResourceNotFoundException;

import java.time.Instant;
import java.util.stream.Collectors;

/**
 * Turns every failure into the common Pharmap error body
 * {@code { timestamp, status, error, message, path }}. Spring MVC's own exceptions
 * (bad JSON, missing/invalid parameter, wrong method...) are converted too, so clients see one format.
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    ResponseEntity<ApiError> notFound(ResourceNotFoundException ex, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(InvalidRequestException.class)
    ResponseEntity<ApiError> invalid(InvalidRequestException ex, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, ex.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(DuplicateLicenseException.class)
    ResponseEntity<ApiError> duplicate(DuplicateLicenseException ex, HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, ex.getMessage(), request.getRequestURI());
    }

    /** Safety net for races: two concurrent requests passing the existence check, the DB constraint wins. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiError> integrity(DataIntegrityViolationException ex, HttpServletRequest request) {
        log.warn("Data integrity violation on {}: {}", request.getRequestURI(), ex.getMostSpecificCause().getMessage());
        return build(HttpStatus.CONFLICT, "The request conflicts with existing data (e.g. duplicate license number)",
                request.getRequestURI());
    }

    /** {@code @PreAuthorize} refused: the role is right but the pharmacy is not the caller's. */
    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiError> denied(AccessDeniedException ex, HttpServletRequest request) {
        String message = ex instanceof AuthorizationDeniedException ? "You can only manage your own pharmacy" : ex.getMessage();
        return build(HttpStatus.FORBIDDEN, message, request.getRequestURI());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> unexpected(Exception ex, HttpServletRequest request) {
        log.error("Unexpected error on {}", request.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected server error", request.getRequestURI());
    }

    /** Single exit point for every exception handled by {@link ResponseEntityExceptionHandler}. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
                                                             HttpStatusCode statusCode, WebRequest request) {
        String message;
        if (ex instanceof MethodArgumentNotValidException invalid) {
            message = invalid.getBindingResult().getFieldErrors().stream()
                    .map(GlobalExceptionHandler::describe)
                    .sorted()
                    .collect(Collectors.joining("; "));
        } else if (body instanceof ProblemDetail problem && problem.getDetail() != null) {
            message = problem.getDetail();
        } else {
            message = ex.getMessage();
        }
        String path = request instanceof ServletWebRequest web ? web.getRequest().getRequestURI() : "";
        HttpStatus status = HttpStatus.resolve(statusCode.value());
        ApiError error = new ApiError(Instant.now(), statusCode.value(),
                status != null ? status.getReasonPhrase() : "Error", message, path);
        return new ResponseEntity<>(error, headers, statusCode);
    }

    private static String describe(FieldError e) {
        return e.getField() + " " + e.getDefaultMessage();
    }

    private static ResponseEntity<ApiError> build(HttpStatus status, String message, String path) {
        return ResponseEntity.status(status)
                .body(new ApiError(Instant.now(), status.value(), status.getReasonPhrase(), message, path));
    }
}
