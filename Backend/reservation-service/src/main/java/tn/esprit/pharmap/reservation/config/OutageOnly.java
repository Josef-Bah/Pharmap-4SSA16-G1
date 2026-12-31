package tn.esprit.pharmap.reservation.config;

import java.util.function.Predicate;
import tn.esprit.pharmap.reservation.exception.ApiException;

/** Le disjoncteur ne compte que les pannes : un refus normal (400, 404, 409) ne doit pas l'ouvrir. */
public class OutageOnly implements Predicate<Throwable> {
	@Override
	public boolean test(Throwable error) {
		return !(error instanceof ApiException refusal) || refusal.getStatus().is5xxServerError();
	}
}
