package tn.esprit.pharmap.stock.messaging;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import tn.esprit.pharmap.stock.domain.OutboxEvent;
import tn.esprit.pharmap.stock.repository.OutboxEventRepository;
import tn.esprit.pharmap.stock.repository.StockHoldRepository;
import tn.esprit.pharmap.stock.repository.StockItemRepository;
import tn.esprit.pharmap.stock.repository.StockMovementRepository;
import tn.esprit.pharmap.stock.security.TestTokens;
import tn.esprit.pharmap.stock.service.StockService;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/** L'outbox garantit qu'aucun événement n'est perdu quand le broker est indisponible. */
@SpringBootTest
@ActiveProfiles("test")
class OutboxRelayTest {

    @Autowired StockService stock;
    @Autowired OutboxRelay relay;
    @Autowired OutboxEventRepository outbox;
    @Autowired StockHoldRepository holds;
    @Autowired StockMovementRepository movements;
    @Autowired StockItemRepository items;
    @MockitoBean EventPublisher publisher;

    @BeforeEach
    void cleanDatabase() {
        reset(publisher);
        outbox.deleteAll();
        holds.deleteAll();
        movements.deleteAll();
        items.deleteAll();
    }

    @Test
    void pendingEventsArePublishedOnceThenMarkedAsSent() {
        stock.updateStock(1, 10, 8, null);
        assertThat(outbox.countByPublishedAtIsNull()).isEqualTo(1);

        assertThat(relay.publishPending()).isEqualTo(1);
        assertThat(relay.publishPending()).isZero();    // plus rien à envoyer

        verify(publisher, times(1)).publish(eq("stock.replenished"), contains("\"type\":\"stock.replenished\""), any());
        assertThat(outbox.countByPublishedAtIsNull()).isZero();
        OutboxEvent sent = outbox.findAll().get(0);
        assertThat(sent.getPublishedAt()).isNotNull();
        assertThat(sent.getPayload()).contains("\"pharmacyId\":1", "\"drugId\":10", "\"available\":8");
    }

    @Test
    void whenTheBrokerIsDownEventsStayPendingAndAreSentOnceItIsBack() {
        stock.updateStock(1, 10, 8, null);
        doThrow(new IllegalStateException("broker down")).when(publisher).publish(anyString(), anyString(), any());

        assertThat(relay.publishPending()).isZero();
        assertThat(relay.publishPending()).isZero();
        OutboxEvent waiting = outbox.findAll().get(0);
        assertThat(waiting.getPublishedAt()).isNull();
        assertThat(waiting.getAttempts()).isEqualTo(2);

        reset(publisher);
        doNothing().when(publisher).publish(anyString(), anyString(), any());

        assertThat(relay.publishPending()).isEqualTo(1);
        assertThat(outbox.countByPublishedAtIsNull()).isZero();
    }

    @Test
    void eventsAreSentInTheOrderTheyHappened() {
        stock.updateStock(1, 10, 6, null);                                            // replenished
        stock.hold(new StockService.HoldCommand(1, 1, 10, 6, null));                  // out

        relay.publishPending();

        var inOrder = org.mockito.Mockito.inOrder(publisher);
        inOrder.verify(publisher).publish(eq("stock.replenished"), anyString(), any());
        inOrder.verify(publisher).publish(eq("stock.out"), anyString(), any());
        List<OutboxEvent> all = outbox.findAll();
        assertThat(all).hasSize(2).allMatch(e -> e.getPublishedAt() != null);
    }

    @Test
    void theUsersTokenIsSentWithTheEventThenErasedFromTheDatabase() {
        SecurityContextHolder.getContext().setAuthentication(TestTokens.authentication("pharmacien", 1L, "PHARMACIST"));
        stock.updateStock(1, 10, 8, null);
        SecurityContextHolder.clearContext();       // le relais tourne plus tard, dans un autre thread
        assertThat(outbox.findAll().get(0).getBearerToken()).isEqualTo("jeton-pharmacien");

        relay.publishPending();

        verify(publisher).publish(eq("stock.replenished"), anyString(), eq("jeton-pharmacien"));
        assertThat(outbox.findAll().get(0).getBearerToken()).isNull();
    }

    @AfterEach
    void forgetUser() {
        SecurityContextHolder.clearContext();
    }
}
