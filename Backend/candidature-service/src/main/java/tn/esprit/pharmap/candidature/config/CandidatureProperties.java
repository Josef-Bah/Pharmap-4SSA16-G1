package tn.esprit.pharmap.candidature.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Paramètres métier du service (préfixe {@code pharmap.candidature}).
 *
 * @param decisionTtlMinutes délai maximal (en minutes) pour accepter ou refuser une candidature
 */
@ConfigurationProperties(prefix = "pharmap.candidature")
public record CandidatureProperties(
        @DefaultValue("1440") int decisionTtlMinutes) {
}
