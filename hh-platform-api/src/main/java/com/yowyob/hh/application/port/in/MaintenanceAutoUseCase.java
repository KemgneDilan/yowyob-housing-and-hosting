package com.yowyob.hh.application.port.in;

import java.time.LocalDate;
import java.util.UUID;
import reactor.core.publisher.Mono;
import com.yowyob.hh.domain.model.Blocage;

/** UC14b — Nuit de maintenance posée automatiquement après un séjour terminé (idempotent). */
public interface MaintenanceAutoUseCase {
    Mono<Blocage> creerBlocageAuto(UUID hebergementId, LocalDate jourDepart);
}
