package tn.esprit.pharmap.prescription.security;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import tn.esprit.pharmap.prescription.domain.Prescription;
import tn.esprit.pharmap.prescription.service.PrescriptionErrors.AccessDenied;
import tn.esprit.pharmap.prescription.service.PrescriptionService;

/**
 * Règles d'appartenance qu'un rôle seul ne peut pas exprimer :
 * <ul>
 *     <li>un PATIENT n'accède qu'à ses ordonnances (claim {@code sub} = identifiant Keycloak) ;</li>
 *     <li>un PHARMACIST n'accède qu'aux ordonnances de sa pharmacie (claim {@code pharmacyId}) ;</li>
 *     <li>un ADMIN accède à toutes.</li>
 * </ul>
 */
@Component
public class PrescriptionAccess {

    private final PrescriptionService service;

    public PrescriptionAccess(PrescriptionService service) {
        this.service = service;
    }

    /** Lire une ordonnance : son patient, sa pharmacie ou un administrateur (403 sinon, 404 si inconnue). */
    public Prescription requireRead(long prescriptionId, JwtAuthenticationToken caller) {
        Prescription p = service.get(prescriptionId);
        boolean owner = hasRole(caller, SecurityConfig.PATIENT)
                && caller.getToken().getSubject().equals(p.getPatientKeycloakId());
        if (!owner && !managesPharmacy(p.getPharmacyId(), caller)) {
            throw new AccessDenied("L'ordonnance " + prescriptionId + " ne vous concerne pas");
        }
        return p;
    }

    /** Valider ou rejeter : seulement la pharmacie destinataire (ou un administrateur). */
    public void requireDecision(long prescriptionId, JwtAuthenticationToken caller) {
        requirePharmacy(service.get(prescriptionId).getPharmacyId(), caller);
    }

    public void requirePharmacy(long pharmacyId, JwtAuthenticationToken caller) {
        if (!managesPharmacy(pharmacyId, caller)) {
            throw new AccessDenied("Vous ne gérez pas la pharmacie " + pharmacyId);
        }
    }

    private static boolean managesPharmacy(long pharmacyId, JwtAuthenticationToken caller) {
        return hasRole(caller, SecurityConfig.ADMIN)
                || (hasRole(caller, SecurityConfig.PHARMACIST) && Long.valueOf(pharmacyId).equals(pharmacyOf(caller.getToken())));
    }

    private static Long pharmacyOf(Jwt jwt) {
        return jwt.getClaim("pharmacyId") instanceof Number n ? n.longValue() : null;
    }

    private static boolean hasRole(JwtAuthenticationToken caller, String role) {
        return caller.getAuthorities().stream().anyMatch(a -> ("ROLE_" + role).equals(a.getAuthority()));
    }
}
