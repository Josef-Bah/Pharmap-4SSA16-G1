package tn.esprit.pharmap.stock.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tn.esprit.pharmap.stock.config.StockProperties;
import tn.esprit.pharmap.stock.domain.HoldStatus;
import tn.esprit.pharmap.stock.domain.MovementType;
import tn.esprit.pharmap.stock.domain.StockHold;
import tn.esprit.pharmap.stock.domain.StockItem;
import tn.esprit.pharmap.stock.domain.StockLevel;
import tn.esprit.pharmap.stock.domain.StockMovement;
import tn.esprit.pharmap.stock.integration.ReferenceChecker;
import tn.esprit.pharmap.stock.messaging.OutboxService;
import tn.esprit.pharmap.stock.repository.StockHoldRepository;
import tn.esprit.pharmap.stock.repository.StockItemRepository;
import tn.esprit.pharmap.stock.repository.StockMovementRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * Règles métier du stock.
 * <ul>
 *   <li><b>Aucune double réservation</b> : chaque écriture est protégée par le verrou optimiste
 *       ({@code @Version}) ; en cas de conflit, l'opération est rejouée avec une disponibilité
 *       relue, donc le résultat est toujours cohérent.</li>
 *   <li><b>Opérations idempotentes</b> : {@code hold}, {@code release} et {@code confirm} sont
 *       indexés par {@code reservationId} ; les rejouer ne change rien.</li>
 *   <li><b>Événements fiables</b> : écrits dans la même transaction (outbox).</li>
 * </ul>
 */
@Service
public class StockService {

    private static final Logger log = LoggerFactory.getLogger(StockService.class);

    /** Demande de blocage envoyée par reservation-service. */
    public record HoldCommand(long reservationId, long pharmacyId, long drugId, int quantity, Integer ttlMinutes) {
    }

    /** Résultat d'une opération sur un blocage ; {@code replayed} vaut true si l'opération était déjà faite. */
    public record HoldResult(StockHold hold, StockItem item, boolean replayed) {
    }

    /** Tableau de bord d'une pharmacie. */
    public record StockSummary(long pharmacyId, int references, long totalUnits, long reservedUnits,
                               long availableUnits, int outOfStock, int lowStock, List<StockItem> needsAttention) {
    }

    /** Résultat d'une vérification de disponibilité destinée au parcours d'achat. */
    public record AvailabilityCheck(long pharmacyId, long drugId, int requestedQuantity, int availableQuantity,
                                    boolean sufficient) {
    }

    private final StockItemRepository items;
    private final StockMovementRepository movements;
    private final StockHoldRepository holds;
    private final OutboxService outbox;
    private final ReferenceChecker references;
    private final StockProperties props;
    private final Clock clock;
    private final TransactionTemplate tx;

    public StockService(StockItemRepository items,
                        StockMovementRepository movements,
                        StockHoldRepository holds,
                        OutboxService outbox,
                        ReferenceChecker references,
                        StockProperties props,
                        Clock clock,
                        PlatformTransactionManager transactionManager) {
        this.items = items;
        this.movements = movements;
        this.holds = holds;
        this.outbox = outbox;
        this.references = references;
        this.props = props;
        this.clock = clock;
        this.tx = new TransactionTemplate(transactionManager);
    }

    // ------------------------------------------------------------------ lectures

    /** Pharmacies ayant au moins {@code minQuantity} unités réservables du médicament, les mieux fournies d'abord. */
    public List<StockItem> findAvailable(long drugId, int minQuantity) {
        references.assertDrugExists(drugId);
        return items.findAvailableByDrug(drugId, Math.max(1, minQuantity));
    }

    public List<StockItem> findByPharmacy(long pharmacyId, StockLevel levelFilter) {
        references.assertPharmacyExists(pharmacyId);
        List<StockItem> all = items.findByPharmacyIdOrderByDrugIdAsc(pharmacyId);
        return levelFilter == null ? all : all.stream().filter(i -> i.level() == levelFilter).toList();
    }

    /**
     * Vérifie une demande d'achat sans créer de blocage. Les références sont vérifiées dans
     * leurs services propriétaires avant d'utiliser la disponibilité locale.
     */
    public AvailabilityCheck checkAvailability(long pharmacyId, long drugId, int requestedQuantity) {
        references.assertPharmacyExists(pharmacyId);
        references.assertDrugExists(drugId);
        int available = items.findByPharmacyIdAndDrugId(pharmacyId, drugId)
                .map(StockItem::available)
                .orElse(0);
        return new AvailabilityCheck(pharmacyId, drugId, requestedQuantity, available,
                available >= requestedQuantity);
    }

    public StockSummary summarize(long pharmacyId) {
        List<StockItem> all = items.findByPharmacyIdOrderByDrugIdAsc(pharmacyId);
        long total = 0;
        long reserved = 0;
        int out = 0;
        int low = 0;
        for (StockItem item : all) {
            total += item.getQuantity();
            reserved += item.getReservedQuantity();
            switch (item.level()) {
                case OUT_OF_STOCK -> out++;
                case LOW -> low++;
                case AVAILABLE -> {
                }
            }
        }
        List<StockItem> attention = all.stream()
                .filter(i -> i.level() != StockLevel.AVAILABLE)
                .sorted(Comparator.comparingInt(StockItem::available))
                .limit(5)
                .toList();
        return new StockSummary(pharmacyId, all.size(), total, reserved, total - reserved, out, low, attention);
    }

    public List<StockMovement> movements(long stockItemId, int limit) {
        if (!items.existsById(stockItemId)) {
            throw new StockErrors.StockNotFound(stockItemId);
        }
        int size = Math.min(Math.max(limit, 1), 200);
        return movements.findByStockItemIdOrderByCreatedAtDescIdDesc(stockItemId, PageRequest.of(0, size));
    }

    // ------------------------------------------------------------------ écritures

    /** Fixe la quantité physique d'un médicament dans une pharmacie (création si besoin). */
    public StockItem updateStock(long pharmacyId, long drugId, int quantity, Integer lowStockThreshold) {
        // Appels réseau en dehors de la transaction : on ne garde jamais une connexion ouverte pendant un appel distant.
        references.assertPharmacyExists(pharmacyId);
        references.assertDrugExists(drugId);
        return retrying(() -> doUpdate(pharmacyId, drugId, quantity, lowStockThreshold));
    }

    /** Supprime un article uniquement s'il n'a ni réservation ni historique à préserver. */
    public void deleteStock(long stockItemId) {
        tx.executeWithoutResult(status -> {
            StockItem item = items.findById(stockItemId)
                    .orElseThrow(() -> new StockErrors.StockNotFound(stockItemId));
            if (item.getReservedQuantity() > 0 || holds.existsByStockItemId(stockItemId)) {
                throw new StockErrors.InvalidOperation(
                        "Un article avec des réservations ne peut pas être supprimé");
            }
            if (movements.existsByStockItemId(stockItemId)) {
                throw new StockErrors.InvalidOperation(
                        "Un article avec un historique de mouvements ne peut pas être supprimé");
            }
            items.delete(item);
        });
    }

    /** Bloque des unités pour une réservation. Idempotent sur {@code reservationId}. */
    public HoldResult hold(HoldCommand command) {
        return retrying(() -> doHold(command));
    }

    /** Libère un blocage (réservation annulée). Idempotent. */
    public HoldResult release(long reservationId) {
        return retrying(() -> doRelease(reservationId, HoldStatus.RELEASED));
    }

    /** Confirme le retrait : les unités quittent définitivement le stock. Idempotent. */
    public HoldResult confirm(long reservationId) {
        return retrying(() -> doConfirm(reservationId));
    }

    /** Appelé par le listener RabbitMQ : tolère les messages rejoués et les réservations inconnues. */
    public void releaseFromEvent(long reservationId, HoldStatus closing) {
        try {
            retrying(() -> doRelease(reservationId, closing));
            log.info("Stock libéré suite à l'événement pour la réservation {} ({})", reservationId, closing);
        } catch (StockErrors.HoldNotFound unknown) {
            log.info("Événement ignoré : aucun blocage pour la réservation {}", reservationId);
        } catch (StockErrors.InvalidOperation alreadyPickedUp) {
            log.warn("Événement ignoré pour la réservation {} : {}", reservationId, alreadyPickedUp.getMessage());
        }
    }

    /**
     * Filet de sécurité : libère les blocages dont le délai est dépassé, même si l'événement
     * {@code reservation.expired} n'est jamais arrivé (message perdu, service en panne...).
     */
    public int expireOverdueHolds(Instant now) {
        List<StockHold> overdue = holds.findByStatusAndExpiresAtBefore(
                HoldStatus.ACTIVE, now, PageRequest.of(0, props.expiryBatchSize()));
        int expired = 0;
        for (StockHold hold : overdue) {
            try {
                retrying(() -> doRelease(hold.getReservationId(), HoldStatus.EXPIRED));
                expired++;
            } catch (RuntimeException failure) {
                log.warn("Expiration impossible pour la réservation {} : {}", hold.getReservationId(), failure.toString());
            }
        }
        if (expired > 0) {
            log.info("{} blocage(s) expiré(s) libéré(s)", expired);
        }
        return expired;
    }

    // ------------------------------------------------------------------ transactions

    private StockItem doUpdate(long pharmacyId, long drugId, int quantity, Integer lowStockThreshold) {
        Instant now = Instant.now(clock);
        StockItem item = items.findByPharmacyIdAndDrugId(pharmacyId, drugId)
                .orElseGet(() -> new StockItem(pharmacyId, drugId, props.defaultLowStockThreshold(), now));
        if (quantity < item.getReservedQuantity()) {
            throw new StockErrors.InvalidOperation("Quantité " + quantity + " inférieure aux "
                    + item.getReservedQuantity() + " unité(s) déjà réservée(s)");
        }
        int availableBefore = item.available();
        int delta = quantity - item.getQuantity();
        item.setQuantity(quantity);
        if (lowStockThreshold != null) {
            item.setLowStockThreshold(lowStockThreshold);
        }
        item.setLastUpdated(now);
        item = items.saveAndFlush(item);
        if (delta != 0) {
            movements.save(new StockMovement(item.getId(), delta > 0 ? MovementType.IN : MovementType.OUT,
                    Math.abs(delta), null, "Mise à jour par le pharmacien", now));
        }
        emitTransitions(item, availableBefore);
        return item;
    }

    private HoldResult doHold(HoldCommand command) {
        Instant now = Instant.now(clock);
        StockHold existing = holds.findByReservationId(command.reservationId()).orElse(null);
        if (existing != null) {
            return replayHold(existing, command);
        }
        StockItem item = items.findByPharmacyIdAndDrugId(command.pharmacyId(), command.drugId())
                .orElseThrow(() -> new StockErrors.StockNotFound(command.pharmacyId(), command.drugId()));
        int availableBefore = item.available();
        if (availableBefore < command.quantity()) {
            throw new StockErrors.InsufficientStock(command.quantity(), availableBefore);
        }
        item.setReservedQuantity(item.getReservedQuantity() + command.quantity());
        item.setLastUpdated(now);
        items.saveAndFlush(item);
        movements.save(new StockMovement(item.getId(), MovementType.HOLD, command.quantity(),
                command.reservationId(), "Blocage pour la réservation " + command.reservationId(), now));
        int ttl = command.ttlMinutes() != null ? command.ttlMinutes() : props.holdTtlMinutes();
        StockHold hold = holds.saveAndFlush(new StockHold(command.reservationId(), item.getId(),
                command.quantity(), now, now.plus(ttl, ChronoUnit.MINUTES)));
        emitTransitions(item, availableBefore);
        return new HoldResult(hold, item, false);
    }

    /** Même réservation rejouée : on renvoie le blocage existant, à condition que la demande soit identique. */
    private HoldResult replayHold(StockHold existing, HoldCommand command) {
        StockItem item = items.findById(existing.getStockItemId())
                .orElseThrow(() -> new IllegalStateException("Blocage orphelin " + existing.getId()));
        boolean sameRequest = item.getPharmacyId() == command.pharmacyId()
                && item.getDrugId() == command.drugId()
                && existing.getQuantity() == command.quantity();
        if (!sameRequest) {
            throw new StockErrors.InvalidOperation("La réservation " + command.reservationId()
                    + " est déjà associée à un autre blocage");
        }
        if (existing.getStatus() == HoldStatus.RELEASED || existing.getStatus() == HoldStatus.EXPIRED) {
            throw new StockErrors.InvalidOperation("Le blocage de la réservation " + command.reservationId()
                    + " est déjà clos (" + existing.getStatus() + ")");
        }
        return new HoldResult(existing, item, true);
    }

    private HoldResult doRelease(long reservationId, HoldStatus closing) {
        Instant now = Instant.now(clock);
        StockHold hold = holds.findByReservationId(reservationId)
                .orElseThrow(() -> new StockErrors.HoldNotFound(reservationId));
        StockItem item = items.findById(hold.getStockItemId())
                .orElseThrow(() -> new IllegalStateException("Blocage orphelin " + hold.getId()));
        switch (hold.getStatus()) {
            case RELEASED, EXPIRED -> {
                return new HoldResult(hold, item, true);
            }
            case CONFIRMED -> throw new StockErrors.InvalidOperation(
                    "La réservation " + reservationId + " est déjà retirée : impossible de libérer");
            case ACTIVE -> {
            }
        }
        int availableBefore = item.available();
        item.setReservedQuantity(Math.max(0, item.getReservedQuantity() - hold.getQuantity()));
        item.setLastUpdated(now);
        items.saveAndFlush(item);
        movements.save(new StockMovement(item.getId(), MovementType.RELEASE, hold.getQuantity(), reservationId,
                closing == HoldStatus.EXPIRED ? "Blocage expiré" : "Blocage libéré", now));
        hold.setStatus(closing);
        hold.setResolvedAt(now);
        holds.save(hold);
        emitTransitions(item, availableBefore);
        return new HoldResult(hold, item, false);
    }

    private HoldResult doConfirm(long reservationId) {
        Instant now = Instant.now(clock);
        StockHold hold = holds.findByReservationId(reservationId)
                .orElseThrow(() -> new StockErrors.HoldNotFound(reservationId));
        StockItem item = items.findById(hold.getStockItemId())
                .orElseThrow(() -> new IllegalStateException("Blocage orphelin " + hold.getId()));
        switch (hold.getStatus()) {
            case CONFIRMED -> {
                return new HoldResult(hold, item, true);
            }
            case RELEASED, EXPIRED -> throw new StockErrors.InvalidOperation(
                    "Le blocage de la réservation " + reservationId + " est clos (" + hold.getStatus() + ")");
            case ACTIVE -> {
            }
        }
        // Le retrait fait sortir les unités du stock ET du réservé : la disponibilité ne change pas.
        item.setQuantity(item.getQuantity() - hold.getQuantity());
        item.setReservedQuantity(Math.max(0, item.getReservedQuantity() - hold.getQuantity()));
        item.setLastUpdated(now);
        items.saveAndFlush(item);
        movements.save(new StockMovement(item.getId(), MovementType.OUT, hold.getQuantity(), reservationId,
                "Retrait en pharmacie", now));
        hold.setStatus(HoldStatus.CONFIRMED);
        hold.setResolvedAt(now);
        holds.save(hold);
        return new HoldResult(hold, item, false);
    }

    /** Publie un événement quand la disponibilité franchit un seuil (rupture, retour en stock, stock bas). */
    private void emitTransitions(StockItem item, int availableBefore) {
        int after = item.available();
        int threshold = item.getLowStockThreshold();
        if (availableBefore == 0 && after > 0) {
            outbox.record("stock.replenished", item);
        } else if (availableBefore > 0 && after == 0) {
            outbox.record("stock.out", item);
        }
        if (after > 0 && after <= threshold && availableBefore > threshold) {
            outbox.record("stock.low", item);
        }
    }

    // ------------------------------------------------------------------ concurrence

    /**
     * Exécute l'opération dans une transaction et la rejoue si un autre thread a modifié la
     * même ligne entre-temps. La disponibilité est relue à chaque essai.
     */
    private <T> T retrying(Supplier<T> operation) {
        RuntimeException last = null;
        for (int attempt = 1; attempt <= props.maxRetries(); attempt++) {
            try {
                return tx.execute(status -> operation.get());
            } catch (OptimisticLockingFailureException | PessimisticLockingFailureException
                     | DataIntegrityViolationException conflict) {
                last = conflict;
                pause(attempt);
            }
        }
        throw new StockErrors.Conflict("Trop de modifications simultanées sur ce stock, réessayez", last);
    }

    private void pause(int attempt) {
        try {
            Thread.sleep(ThreadLocalRandom.current().nextLong(2, 6L + 4L * attempt));
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new StockErrors.Conflict("Opération interrompue", interrupted);
        }
    }
}
