package tn.esprit.pharmap.pharmacy.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/** Rules about one given pharmacy, which a role alone cannot express. */
@Component
public class PharmacyAccess {

    /** An ADMIN manages every pharmacy, a PHARMACIST only the one named by the {@code pharmacyId} claim. */
    public boolean canManage(Long pharmacyId) {
        return isAdmin() || hasRole("PHARMACIST")
                && authentication() instanceof JwtAuthenticationToken token
                && token.getToken().getClaims().get("pharmacyId") instanceof Number own
                && own.longValue() == pharmacyId;
    }

    public boolean isAdmin() {
        return hasRole("ADMIN");
    }

    private static boolean hasRole(String role) {
        Authentication authentication = authentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> ("ROLE_" + role).equals(authority.getAuthority()));
    }

    private static Authentication authentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }
}
