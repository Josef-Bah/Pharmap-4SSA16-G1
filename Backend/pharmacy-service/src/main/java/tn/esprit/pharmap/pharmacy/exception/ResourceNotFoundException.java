package tn.esprit.pharmap.pharmacy.exception;

public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }

    public static ResourceNotFoundException pharmacy(Long id) {
        return new ResourceNotFoundException("Pharmacy " + id + " not found");
    }

    public static ResourceNotFoundException duty(Long pharmacyId, Long dutyId) {
        return new ResourceNotFoundException("Duty " + dutyId + " not found for pharmacy " + pharmacyId);
    }
}
