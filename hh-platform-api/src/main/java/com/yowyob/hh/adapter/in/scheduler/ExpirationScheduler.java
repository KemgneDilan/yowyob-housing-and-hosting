package com.yowyob.hh.adapter.in.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.yowyob.hh.application.port.in.CycleReservationUseCase;
import com.yowyob.hh.application.port.out.DistributedLock;

/** UC17 — expire les demandes restées sans réponse au-delà de leur date limite (I4). Toutes les minutes, sous verrou Redis. */
@Component
@ConditionalOnProperty(name = "hh.workers.schedulers-enabled", havingValue = "true", matchIfMissing = true)
public class ExpirationScheduler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ExpirationScheduler.class);

    private final CycleReservationUseCase cycle;
    private final DistributedLock lock;

    public ExpirationScheduler(CycleReservationUseCase cycle, DistributedLock lock) {
        this.cycle = cycle;
        this.lock = lock;
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 15_000)
    public void executer() {
        LotsReservation.executer(lock, "expiration-job", cycle::expirerLot, LOGGER)
                .subscribe(n -> {
                    if (n > 0) {
                        LOGGER.info("{} demandes expirées", n);
                    }
                }, e -> LOGGER.error("Tâche expiration-job en échec", e));
    }
}
