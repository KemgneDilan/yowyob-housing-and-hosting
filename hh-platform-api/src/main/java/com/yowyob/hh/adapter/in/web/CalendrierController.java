package com.yowyob.hh.adapter.in.web;

import jakarta.validation.Valid;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import com.yowyob.hh.adapter.in.web.dto.BlocageRequest;
import com.yowyob.hh.adapter.in.web.dto.BlocageResponse;
import com.yowyob.hh.adapter.in.web.dto.CalendrierResponse;
import com.yowyob.hh.application.port.in.Acteur;
import com.yowyob.hh.application.port.in.BloquerDatesUseCase;
import com.yowyob.hh.application.port.in.ConsulterCalendrierUseCase;
import com.yowyob.hh.domain.model.Periode;

/** UC3 (public), UC14a. */
@RestController
public class CalendrierController {

    private final ConsulterCalendrierUseCase calendrier;
    private final BloquerDatesUseCase blocages;

    public CalendrierController(ConsulterCalendrierUseCase calendrier, BloquerDatesUseCase blocages) {
        this.calendrier = calendrier;
        this.blocages = blocages;
    }

    /** UC3 — ?mois=2027-01 (mois courant par défaut). */
    @GetMapping("/api/hebergements/{id}/calendrier")
    public Mono<ResponseEntity<CalendrierResponse>> getCalendrier(@PathVariable UUID id,
            @RequestParam(required = false) YearMonth mois) {
        return calendrier.getCalendrier(id, mois).map(c -> ResponseEntity.ok(CalendrierResponse.from(c)));
    }

    @PostMapping("/api/hebergements/{id}/blocages")
    public Mono<ResponseEntity<BlocageResponse>> bloquerDates(@PathVariable UUID id,
            @Valid @RequestBody BlocageRequest req, @AuthenticationPrincipal Acteur acteur) {
        return Mono.fromCallable(() -> new Periode(req.debut(), req.fin()))
                .flatMap(p -> blocages.bloquerDates(id, p, req.type(), acteur))
                .map(b -> ResponseEntity.status(HttpStatus.CREATED).body(BlocageResponse.from(b)));
    }

    @PostMapping("/api/blocages/{id}/terminer")
    public Mono<ResponseEntity<BlocageResponse>> terminerBlocage(@PathVariable UUID id,
            @AuthenticationPrincipal Acteur acteur) {
        return blocages.terminerBlocage(id, acteur).map(b -> ResponseEntity.ok(BlocageResponse.from(b)));
    }
}
