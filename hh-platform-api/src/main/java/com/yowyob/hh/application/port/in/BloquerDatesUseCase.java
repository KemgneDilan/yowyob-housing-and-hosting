package com.yowyob.hh.application.port.in;

import java.util.UUID;
import reactor.core.publisher.Mono;
import com.yowyob.hh.domain.enums.TypeBlocage;
import com.yowyob.hh.domain.model.Blocage;
import com.yowyob.hh.domain.model.Periode;

/** UC14a — Bloquer des dates (maintenance, usage personnel) et lever un blocage. */
public interface BloquerDatesUseCase {
    Mono<Blocage> bloquerDates(UUID hebergementId, Periode periode, TypeBlocage type, Acteur acteur);

    Mono<Blocage> terminerBlocage(UUID blocageId, Acteur acteur);
}
