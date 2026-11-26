package tn.esprit.pharmap.stock.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Paramètres métier du service (préfixe {@code pharmap.stock}).
 *
 * @param holdTtlMinutes           durée de vie d'un blocage : 120 min de réservation + 5 min de marge
 * @param defaultLowStockThreshold seuil « stock bas » appliqué aux nouveaux articles
 * @param maxRetries               tentatives en cas de conflit de concurrence (verrou optimiste)
 * @param expiryBatchSize          nombre maximal de blocages expirés traités à chaque passage
 */
@ConfigurationProperties(prefix = "pharmap.stock")
public record StockProperties(
        @DefaultValue("125") int holdTtlMinutes,
        @DefaultValue("5") int defaultLowStockThreshold,
        @DefaultValue("8") int maxRetries,
        @DefaultValue("100") int expiryBatchSize) {
}
