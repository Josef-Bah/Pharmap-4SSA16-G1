package tn.esprit.atelier3.candidature.exception;

public class InvalidApplicationDateException extends RuntimeException {

    public InvalidApplicationDateException() {
        super("applicationDate must not be in the future");
    }
}
