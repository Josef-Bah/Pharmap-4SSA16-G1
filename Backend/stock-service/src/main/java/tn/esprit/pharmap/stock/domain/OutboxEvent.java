package tn.esprit.pharmap.stock.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Événement métier à publier, écrit dans la MÊME transaction que le changement de stock
 * (pattern « transactional outbox »). Un relais le publie ensuite vers RabbitMQ : aucun
 * événement n'est perdu si le broker est indisponible au moment de la modification.
 */
@Entity
@Table(name = "outbox_event", indexes = @Index(name = "idx_outbox_pending", columnList = "published_at"))
@Getter
@Setter
@NoArgsConstructor
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "routing_key", nullable = false, length = 80)
    private String routingKey;

    @Column(nullable = false, length = 2000)
    private String payload;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(nullable = false)
    private int attempts;

    /**
     * Jeton de l'utilisateur à l'origine de l'événement, transmis dans le message RabbitMQ.
     * Effacé dès la publication ; null pour un événement du système (blocage expiré).
     */
    @Column(name = "bearer_token", length = 4096)
    private String bearerToken;

    public OutboxEvent(String routingKey, String payload, Instant createdAt, String bearerToken) {
        this.routingKey = routingKey;
        this.payload = payload;
        this.createdAt = createdAt;
        this.bearerToken = bearerToken;
    }
}
