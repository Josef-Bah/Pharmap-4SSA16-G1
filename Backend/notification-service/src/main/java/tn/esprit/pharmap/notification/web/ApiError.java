package tn.esprit.pharmap.notification.web;

import java.time.Instant;

/** Error body shared by all Pharmap services: { timestamp, status, error, message, path }. */
public record ApiError(Instant timestamp, int status, String error, String message, String path) {
}
