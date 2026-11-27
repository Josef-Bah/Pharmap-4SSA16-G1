package tn.esprit.pharmap.pharmacy.exception;

public class DuplicateLicenseException extends RuntimeException {

    public DuplicateLicenseException(String licenseNumber) {
        super("A pharmacy with license number '" + licenseNumber + "' already exists");
    }
}
