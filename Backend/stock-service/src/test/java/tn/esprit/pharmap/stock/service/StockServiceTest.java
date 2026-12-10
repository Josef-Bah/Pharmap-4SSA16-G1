package tn.esprit.pharmap.stock.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import tn.esprit.pharmap.stock.domain.HoldStatus;
import tn.esprit.pharmap.stock.domain.MovementType;
import tn.esprit.pharmap.stock.domain.OutboxEvent;
import tn.esprit.pharmap.stock.domain.StockItem;
import tn.esprit.pharmap.stock.domain.StockLevel;
import tn.esprit.pharmap.stock.domain.StockMovement;
import tn.esprit.pharmap.stock.repository.OutboxEventRepository;
import tn.esprit.pharmap.stock.repository.StockHoldRepository;
import tn.esprit.pharmap.stock.repository.StockItemRepository;
import tn.esprit.pharmap.stock.repository.StockMovementRepository;
import tn.esprit.pharmap.stock.service.StockService.HoldCommand;
import tn.esprit.pharmap.stock.service.StockService.HoldResult;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class StockServiceTest {

    private static final long PHARMACY = 1L;
    private static final long DRUG = 10L;

    @Autowired StockService stock;
    @Autowired StockItemRepository items;
    @Autowired StockHoldRepository holds;
    @Autowired StockMovementRepository movements;
    @Autowired OutboxEventRepository outbox;

    @BeforeEach
    void cleanDatabase() {
        outbox.deleteAll();
        holds.deleteAll();
        movements.deleteAll();
        items.deleteAll();
    }

    private List<String> publishedKeys() {
        return outbox.findAll().stream().map(OutboxEvent::getRoutingKey).toList();
    }

    private HoldCommand hold(long reservationId, int quantity) {
        return new HoldCommand(reservationId, PHARMACY, DRUG, quantity, null);
    }

    // ---------------------------------------------------------------- mise à jour du stock

    @Test
    void updateCreatesTheItemLogsAnInMovementAndAnnouncesReplenishment() {
        StockItem item = stock.updateStock(PHARMACY, DRUG, 12, null);

        assertThat(item.getId()).isNotNull();
        assertThat(item.getQuantity()).isEqualTo(12);
        assertThat(item.available()).isEqualTo(12);
        assertThat(item.getLowStockThreshold()).isEqualTo(5);
        assertThat(item.level()).isEqualTo(StockLevel.AVAILABLE);

        List<StockMovement> log = stock.movements(item.getId(), 10);
        assertThat(log).hasSize(1);
        assertThat(log.get(0).getType()).isEqualTo(MovementType.IN);
        assertThat(log.get(0).getQuantity()).isEqualTo(12);
        assertThat(publishedKeys()).containsExactly("stock.replenished");
    }

    @Test
    void updatingToTheSameQuantityChangesNothing() {
        StockItem item = stock.updateStock(PHARMACY, DRUG, 8, null);
        stock.updateStock(PHARMACY, DRUG, 8, null);

        assertThat(stock.movements(item.getId(), 10)).hasSize(1);
        assertThat(items.count()).isEqualTo(1);
    }

    @Test
    void deletesAnItemWithoutReservationsOrMovementHistory() {
        StockItem item = stock.updateStock(PHARMACY, DRUG, 0, null);

        stock.deleteStock(item.getId());

        assertThat(items.existsById(item.getId())).isFalse();
    }

    @Test
    void refusesToDeleteAnItemWithMovementHistory() {
        StockItem item = stock.updateStock(PHARMACY, DRUG, 5, null);

        assertThatThrownBy(() -> stock.deleteStock(item.getId()))
                .isInstanceOf(StockErrors.InvalidOperation.class)
                .hasMessageContaining("historique");
        assertThat(items.existsById(item.getId())).isTrue();
    }

    @Test
    void refusesToDeleteAnItemWithReservations() {
        StockItem item = stock.updateStock(PHARMACY, DRUG, 5, null);
        stock.hold(hold(100, 1));

        assertThatThrownBy(() -> stock.deleteStock(item.getId()))
                .isInstanceOf(StockErrors.InvalidOperation.class)
                .hasMessageContaining("réservations");
        assertThat(items.existsById(item.getId())).isTrue();
    }

    @Test
    void deletingAnUnknownItemIsNotFound() {
        assertThatThrownBy(() -> stock.deleteStock(999L))
                .isInstanceOf(StockErrors.StockNotFound.class);
    }

    @Test
    void loweringTheStockLogsAnOutMovement() {
        StockItem item = stock.updateStock(PHARMACY, DRUG, 10, null);
        stock.updateStock(PHARMACY, DRUG, 7, null);

        List<StockMovement> log = stock.movements(item.getId(), 10);
        assertThat(log).hasSize(2);
        assertThat(log.get(0).getType()).isEqualTo(MovementType.OUT);
        assertThat(log.get(0).getQuantity()).isEqualTo(3);
    }

    @Test
    void cannotSetTheQuantityBelowWhatIsAlreadyReserved() {
        stock.updateStock(PHARMACY, DRUG, 10, null);
        stock.hold(hold(1, 6));

        assertThatThrownBy(() -> stock.updateStock(PHARMACY, DRUG, 5, null))
                .isInstanceOf(StockErrors.InvalidOperation.class)
                .hasMessageContaining("6");
    }

    @Test
    void crossingTheThresholdAnnouncesLowStockThenOutOfStock() {
        stock.updateStock(PHARMACY, DRUG, 20, 5);
        stock.hold(hold(1, 16));   // 4 restants : sous le seuil de 5
        stock.hold(hold(2, 4));    // 0 restant

        assertThat(publishedKeys()).containsExactly("stock.replenished", "stock.low", "stock.out");
    }

    // ---------------------------------------------------------------- blocage (hold)

    @Test
    void holdReservesUnitsWithoutRemovingThemFromTheShelf() {
        stock.updateStock(PHARMACY, DRUG, 10, null);

        HoldResult result = stock.hold(hold(100, 4));

        assertThat(result.replayed()).isFalse();
        assertThat(result.hold().getStatus()).isEqualTo(HoldStatus.ACTIVE);
        assertThat(result.item().getQuantity()).isEqualTo(10);
        assertThat(result.item().getReservedQuantity()).isEqualTo(4);
        assertThat(result.item().available()).isEqualTo(6);
        assertThat(result.hold().getExpiresAt()).isAfter(Instant.now().plus(120, ChronoUnit.MINUTES));
    }

    @Test
    void holdIsIdempotentOnTheReservationId() {
        stock.updateStock(PHARMACY, DRUG, 10, null);

        HoldResult first = stock.hold(hold(100, 4));
        HoldResult replay = stock.hold(hold(100, 4));

        assertThat(replay.replayed()).isTrue();
        assertThat(replay.hold().getId()).isEqualTo(first.hold().getId());
        assertThat(items.findAll().get(0).getReservedQuantity()).isEqualTo(4);   // bloqué UNE seule fois
        assertThat(holds.count()).isEqualTo(1);
    }

    @Test
    void reusingAReservationIdWithAnotherQuantityIsRefused() {
        stock.updateStock(PHARMACY, DRUG, 10, null);
        stock.hold(hold(100, 4));

        assertThatThrownBy(() -> stock.hold(hold(100, 5)))
                .isInstanceOf(StockErrors.InvalidOperation.class);
    }

    @Test
    void holdFailsWithTheAvailableQuantityWhenStockIsInsufficient() {
        stock.updateStock(PHARMACY, DRUG, 3, null);

        assertThatThrownBy(() -> stock.hold(hold(100, 4)))
                .isInstanceOfSatisfying(StockErrors.InsufficientStock.class, e -> {
                    assertThat(e.requested()).isEqualTo(4);
                    assertThat(e.available()).isEqualTo(3);
                });
        assertThat(holds.count()).isZero();
        assertThat(items.findAll().get(0).getReservedQuantity()).isZero();
    }

    @Test
    void availabilityCheckUsesOnlyUnreservedUnitsAndDoesNotCreateAHold() {
        stock.updateStock(PHARMACY, DRUG, 10, null);
        stock.hold(hold(100, 4));

        var sufficient = stock.checkAvailability(PHARMACY, DRUG, 6);
        var insufficient = stock.checkAvailability(PHARMACY, DRUG, 7);

        assertThat(sufficient.availableQuantity()).isEqualTo(6);
        assertThat(sufficient.sufficient()).isTrue();
        assertThat(insufficient.availableQuantity()).isEqualTo(6);
        assertThat(insufficient.sufficient()).isFalse();
        assertThat(holds.count()).isEqualTo(1);
        assertThat(items.findAll().get(0).getReservedQuantity()).isEqualTo(4);
    }

    @Test
    void availabilityCheckForMissingStockReturnsZeroWithoutCreatingAnItem() {
        var check = stock.checkAvailability(PHARMACY, DRUG, 1);

        assertThat(check.availableQuantity()).isZero();
        assertThat(check.sufficient()).isFalse();
        assertThat(items.count()).isZero();
    }

    @Test
    void holdOnAnUnknownStockIsNotFound() {
        assertThatThrownBy(() -> stock.hold(hold(100, 1)))
                .isInstanceOf(StockErrors.StockNotFound.class);
    }

    // ---------------------------------------------------------------- libération et retrait

    @Test
    void releaseGivesTheUnitsBackAndAnnouncesTheirReturnWhenTheItemWasOut() {
        stock.updateStock(PHARMACY, DRUG, 2, null);
        stock.hold(hold(100, 2));                     // rupture
        assertThat(publishedKeys()).contains("stock.out");

        HoldResult released = stock.release(100);

        assertThat(released.hold().getStatus()).isEqualTo(HoldStatus.RELEASED);
        assertThat(released.item().available()).isEqualTo(2);
        assertThat(publishedKeys()).endsWith("stock.replenished");
    }

    @Test
    void releaseIsIdempotent() {
        stock.updateStock(PHARMACY, DRUG, 5, null);
        stock.hold(hold(100, 2));

        stock.release(100);
        HoldResult again = stock.release(100);

        assertThat(again.replayed()).isTrue();
        assertThat(items.findAll().get(0).getReservedQuantity()).isZero();   // pas de double libération
    }

    @Test
    void releasingAnUnknownReservationIsNotFound() {
        assertThatThrownBy(() -> stock.release(999)).isInstanceOf(StockErrors.HoldNotFound.class);
    }

    @Test
    void confirmTakesTheUnitsOutOfTheStockForGood() {
        stock.updateStock(PHARMACY, DRUG, 10, null);
        stock.hold(hold(100, 4));

        HoldResult picked = stock.confirm(100);

        assertThat(picked.hold().getStatus()).isEqualTo(HoldStatus.CONFIRMED);
        assertThat(picked.item().getQuantity()).isEqualTo(6);
        assertThat(picked.item().getReservedQuantity()).isZero();
        assertThat(picked.item().available()).isEqualTo(6);   // la disponibilité ne bouge pas au retrait
        assertThat(stock.confirm(100).replayed()).isTrue();
        assertThat(items.findAll().get(0).getQuantity()).isEqualTo(6);
    }

    @Test
    void aPickedUpReservationCanNoLongerBeReleased() {
        stock.updateStock(PHARMACY, DRUG, 10, null);
        stock.hold(hold(100, 4));
        stock.confirm(100);

        assertThatThrownBy(() -> stock.release(100)).isInstanceOf(StockErrors.InvalidOperation.class);
    }

    @Test
    void aReleasedReservationCanNoLongerBeConfirmed() {
        stock.updateStock(PHARMACY, DRUG, 10, null);
        stock.hold(hold(100, 4));
        stock.release(100);

        assertThatThrownBy(() -> stock.confirm(100)).isInstanceOf(StockErrors.InvalidOperation.class);
    }

    @Test
    void releaseFromAnEventIgnoresUnknownReservationsAndReplays() {
        stock.updateStock(PHARMACY, DRUG, 10, null);
        stock.hold(hold(100, 4));

        stock.releaseFromEvent(999, HoldStatus.RELEASED);          // inconnue : ignorée
        stock.releaseFromEvent(100, HoldStatus.EXPIRED);
        stock.releaseFromEvent(100, HoldStatus.EXPIRED);           // rejouée : sans effet

        assertThat(items.findAll().get(0).getReservedQuantity()).isZero();
        assertThat(holds.findByReservationId(100L).orElseThrow().getStatus()).isEqualTo(HoldStatus.EXPIRED);
    }

    // ---------------------------------------------------------------- expiration automatique

    @Test
    void overdueHoldsAreReleasedEvenIfNoEventEverArrives() {
        stock.updateStock(PHARMACY, DRUG, 10, null);
        stock.hold(new HoldCommand(100, PHARMACY, DRUG, 3, 1));      // expire dans 1 minute
        stock.hold(new HoldCommand(101, PHARMACY, DRUG, 2, 60));     // expire dans 1 heure

        int expired = stock.expireOverdueHolds(Instant.now().plus(5, ChronoUnit.MINUTES));

        assertThat(expired).isEqualTo(1);
        assertThat(holds.findByReservationId(100L).orElseThrow().getStatus()).isEqualTo(HoldStatus.EXPIRED);
        assertThat(holds.findByReservationId(101L).orElseThrow().getStatus()).isEqualTo(HoldStatus.ACTIVE);
        assertThat(items.findAll().get(0).getReservedQuantity()).isEqualTo(2);
    }

    // ---------------------------------------------------------------- concurrence

    @Test
    void concurrentHoldsNeverOversellTheStock() throws Exception {
        stock.updateStock(PHARMACY, DRUG, 10, null);
        int threads = 25;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> outcomes = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            long reservationId = 1000L + i;
            outcomes.add(pool.submit(() -> {
                start.await();
                try {
                    stock.hold(hold(reservationId, 1));
                    return "OK";
                } catch (StockErrors.InsufficientStock soldOut) {
                    return "SOLD_OUT";
                }
            }));
        }
        start.countDown();

        int accepted = 0;
        int refused = 0;
        for (Future<String> outcome : outcomes) {
            if (outcome.get().equals("OK")) {
                accepted++;
            } else {
                refused++;
            }
        }
        pool.shutdown();

        assertThat(accepted).as("réservations acceptées").isEqualTo(10);
        assertThat(refused).as("réservations refusées").isEqualTo(15);
        StockItem item = items.findAll().get(0);
        assertThat(item.getReservedQuantity()).isEqualTo(10);
        assertThat(item.available()).isZero();
        assertThat(holds.count()).isEqualTo(10);
    }

    @Test
    void concurrentReplaysOfTheSameReservationBlockTheUnitsOnlyOnce() throws Exception {
        stock.updateStock(PHARMACY, DRUG, 10, null);
        int threads = 12;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<HoldResult>> outcomes = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            outcomes.add(pool.submit(() -> {
                start.await();
                return stock.hold(hold(500, 3));
            }));
        }
        start.countDown();
        for (Future<HoldResult> outcome : outcomes) {
            assertThat(outcome.get().hold().getStatus()).isEqualTo(HoldStatus.ACTIVE);
        }
        pool.shutdown();

        assertThat(holds.count()).isEqualTo(1);
        assertThat(items.findAll().get(0).getReservedQuantity()).isEqualTo(3);
    }

    // ---------------------------------------------------------------- consultation

    @Test
    void searchReturnsTheBestStockedPharmaciesFirstAndSkipsEmptyOnes() {
        stock.updateStock(1, DRUG, 3, null);
        stock.updateStock(2, DRUG, 9, null);
        stock.updateStock(3, DRUG, 0, null);
        stock.updateStock(4, 99, 50, null);   // autre médicament

        List<StockItem> found = stock.findAvailable(DRUG, 1);

        assertThat(found).extracting(StockItem::getPharmacyId).containsExactly(2L, 1L);
        assertThat(stock.findAvailable(DRUG, 5)).extracting(StockItem::getPharmacyId).containsExactly(2L);
    }

    @Test
    void summaryCountsOutOfStockAndLowItemsAndListsTheOnesNeedingAttention() {
        stock.updateStock(PHARMACY, 1, 20, null);   // disponible
        stock.updateStock(PHARMACY, 2, 3, null);    // stock bas
        stock.updateStock(PHARMACY, 3, 1, null);
        stock.hold(new HoldCommand(1, PHARMACY, 3, 1, null));   // rupture

        StockService.StockSummary summary = stock.summarize(PHARMACY);

        assertThat(summary.references()).isEqualTo(3);
        assertThat(summary.totalUnits()).isEqualTo(24);
        assertThat(summary.reservedUnits()).isEqualTo(1);
        assertThat(summary.availableUnits()).isEqualTo(23);
        assertThat(summary.outOfStock()).isEqualTo(1);
        assertThat(summary.lowStock()).isEqualTo(1);
        assertThat(summary.needsAttention()).extracting(StockItem::getDrugId).containsExactly(3L, 2L);
        assertThat(stock.findByPharmacy(PHARMACY, StockLevel.LOW)).extracting(StockItem::getDrugId).containsExactly(2L);
    }

    @Test
    void movementsOfAnUnknownItemAreNotFound() {
        assertThatThrownBy(() -> stock.movements(424242, 10)).isInstanceOf(StockErrors.StockNotFound.class);
    }
}
