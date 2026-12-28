package com.yowyob.hh.adapter.in.web;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import com.yowyob.hh.adapter.in.web.dto.ChargeRequest;
import com.yowyob.hh.adapter.in.web.dto.DashboardResponse;
import com.yowyob.hh.adapter.in.web.dto.HebergementResponse;
import com.yowyob.hh.adapter.in.web.dto.HebergementUpdateRequest;
import com.yowyob.hh.application.port.in.Acteur;
import com.yowyob.hh.application.port.in.ConfigurerChargesUseCase;
import com.yowyob.hh.application.port.in.ConsulterHebergementUseCase;
import com.yowyob.hh.application.port.in.MesHebergementsUseCase;
import com.yowyob.hh.application.port.in.ModifierHebergementUseCase;
import com.yowyob.hh.application.port.in.RetirerHebergementUseCase;

/** UC22, UC23, UC24, UC13 (charges). */
@RestController
@RequestMapping("/api/hebergements")
public class HebergementController {

    private final MesHebergementsUseCase dashboard;
    private final ConsulterHebergementUseCase consulter;
    private final ModifierHebergementUseCase modifier;
    private final RetirerHebergementUseCase retirer;
    private final ConfigurerChargesUseCase charges;

    public HebergementController(MesHebergementsUseCase dashboard, ConsulterHebergementUseCase consulter,
            ModifierHebergementUseCase modifier, RetirerHebergementUseCase retirer, ConfigurerChargesUseCase charges) {
        this.dashboard = dashboard;
        this.consulter = consulter;
        this.modifier = modifier;
        this.retirer = retirer;
        this.charges = charges;
    }

    /** UC22 — vue : carte, tableau ou tout (défaut). */
    @GetMapping("/mes-hebergements")
    public Mono<ResponseEntity<DashboardResponse>> dashboard(@RequestParam(required = false) String vue,
            @AuthenticationPrincipal Acteur acteur) {
        return dashboard.dashboard(acteur, vue).map(t -> ResponseEntity.ok(DashboardResponse.from(t)));
    }

    @GetMapping("/{id}")
    public Mono<ResponseEntity<HebergementResponse>> getHebergement(@PathVariable UUID id,
            @AuthenticationPrincipal Acteur acteur) {
        return consulter.getHebergement(id, acteur).map(h -> ResponseEntity.ok(HebergementResponse.from(h)));
    }

    @PatchMapping("/{id}")
    public Mono<ResponseEntity<HebergementResponse>> modifier(@PathVariable UUID id,
            @Valid @RequestBody HebergementUpdateRequest req, @AuthenticationPrincipal Acteur acteur) {
        return modifier.modifier(id, req.toCommande(), acteur).map(h -> ResponseEntity.ok(HebergementResponse.from(h)));
    }

    /** UC24 — suppression logique (statut RETIRE), jamais de DELETE physique. */
    @DeleteMapping("/{id}")
    public Mono<ResponseEntity<HebergementResponse>> retirer(@PathVariable UUID id,
            @AuthenticationPrincipal Acteur acteur) {
        return retirer.retirer(id, acteur).map(h -> ResponseEntity.ok(HebergementResponse.from(h)));
    }

    @PostMapping("/{id}/charges")
    public Mono<ResponseEntity<HebergementResponse>> configurerCharges(@PathVariable UUID id,
            @Valid @RequestBody ChargeRequest req, @AuthenticationPrincipal Acteur acteur) {
        return charges.configurerCharges(id, req.toDomain(), acteur)
                .map(h -> ResponseEntity.ok(HebergementResponse.from(h)));
    }
}
