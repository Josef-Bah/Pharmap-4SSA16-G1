package tn.esprit.pharmap.stock.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

/** Libère périodiquement les blocages non retirés à temps. */
@Component
public class HoldExpiryJob {

    private final StockService stock;
    private final Clock clock;

    public HoldExpiryJob(StockService stock, Clock clock) {
        this.stock = stock;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${pharmap.stock.expiry-poll-ms:60000}", initialDelayString = "${pharmap.stock.expiry-poll-ms:60000}")
    public void releaseExpiredHolds() {
        stock.expireOverdueHolds(Instant.now(clock));
    }
}
