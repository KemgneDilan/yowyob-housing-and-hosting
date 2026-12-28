package com.yowyob.hh.adapter.in.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.yowyob.hh.application.port.in.CycleReservationUseCase;
import com.yowyob.hh.application.port.out.DistributedLock;

/** UC18 — passe en TERMINEE les séjours confirmés dont le départ est atteint (déclenche UC14b). Toutes les minutes, sous verrou Redis. */
@Component
@ConditionalOnProperty(name = "hh.workers.schedulers-enabled", havingValue = "true", matchIfMissing = true)
public class CompletionScheduler {

    private static final Logger LOGGER = LoggerFactory.getLogger(CompletionScheduler.class);

    private final CycleReservationUseCase cycle;
    private final DistributedLock lock;

    public CompletionScheduler(CycleReservationUseCase cycle, DistributedLock lock) {
        this.cycle = cycle;
        this.lock = lock;
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 15_000)
    public void executer() {
        LotsReservation.executer(lock, "completion-job", cycle::completerLot, LOGGER)
                .subscribe(n -> {
                    if (n > 0) {
                        LOGGER.info("{} séjours terminés", n);
                    }
                }, e -> LOGGER.error("Tâche completion-job en échec", e));
    }
}
