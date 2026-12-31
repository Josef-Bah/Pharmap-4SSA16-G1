package tn.esprit.pharmap.notification.exception;

public class NotFoundException extends RuntimeException {

    public NotFoundException(String resource, String id) {
        super(resource + " " + id + " not found");
    }
}
