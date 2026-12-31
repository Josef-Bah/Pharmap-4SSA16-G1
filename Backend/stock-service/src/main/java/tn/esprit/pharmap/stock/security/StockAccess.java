package tn.esprit.pharmap.stock.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import tn.esprit.pharmap.stock.repository.StockHoldRepository;
import tn.esprit.pharmap.stock.repository.StockItemRepository;

/**
 * Règle de propriété : un ADMIN gère toutes les pharmacies, un PHARMACIST uniquement la sienne,
 * indiquée par le claim {@code pharmacyId} de son jeton.
 * <p>
 * Un article ou une réservation inconnus sont laissés passer : le service répond alors 404.
 */
@Component("stockAccess")
public class StockAccess {

    private final StockItemRepository items;
    private final StockHoldRepository holds;

    public StockAccess(StockItemRepository items, StockHoldRepository holds) {
        this.items = items;
        this.holds = holds;
    }

    public boolean canManagePharmacy(Authentication user, long pharmacyId) {
        if (hasRole(user, SecurityConfig.ADMIN)) {
            return true;
        }
        return hasRole(user, SecurityConfig.PHARMACIST)
                && user instanceof JwtAuthenticationToken jwt
                && jwt.getToken().getClaim("pharmacyId") instanceof Number own
                && own.longValue() == pharmacyId;
    }

    public boolean canManageItem(Authentication user, long stockItemId) {
        return items.findById(stockItemId)
                .map(item -> canManagePharmacy(user, item.getPharmacyId()))
                .orElse(true);
    }

    public boolean canConfirm(Authentication user, long reservationId) {
        return holds.findByReservationId(reservationId)
                .map(hold -> canManageItem(user, hold.getStockItemId()))
                .orElse(true);
    }

    private static boolean hasRole(Authentication user, String role) {
        return user.getAuthorities().stream().anyMatch(a -> ("ROLE_" + role).equals(a.getAuthority()));
    }
}
