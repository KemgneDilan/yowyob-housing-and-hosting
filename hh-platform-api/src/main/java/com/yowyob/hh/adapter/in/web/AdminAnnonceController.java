package com.yowyob.hh.adapter.in.web;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import com.yowyob.hh.adapter.in.web.dto.AnnonceResponse;
import com.yowyob.hh.adapter.in.web.dto.DecisionRequest;
import com.yowyob.hh.application.port.in.Acteur;
import com.yowyob.hh.application.port.in.ModererAnnonceUseCase;

/** UC15 — permission ANNOUNCE_MODERATE (roles-core, portée dans le JWT). */
@RestController
@RequestMapping("/api/admin/annonces")
@PreAuthorize("hasAuthority('ANNOUNCE_MODERATE')")
public class AdminAnnonceController {

    private final ModererAnnonceUseCase moderer;

    public AdminAnnonceController(ModererAnnonceUseCase moderer) {
        this.moderer = moderer;
    }

    @PostMapping("/{id}/valider")
    public Mono<ResponseEntity<AnnonceResponse>> valider(@PathVariable UUID id, @AuthenticationPrincipal Acteur admin) {
        return moderer.valider(id, admin).map(a -> ResponseEntity.ok(AnnonceResponse.from(a)));
    }

    @PostMapping("/{id}/rejeter")
    public Mono<ResponseEntity<AnnonceResponse>> rejeter(@PathVariable UUID id, @Valid @RequestBody DecisionRequest req,
            @AuthenticationPrincipal Acteur admin) {
        return moderer.rejeter(id, req.motif(), admin).map(a -> ResponseEntity.ok(AnnonceResponse.from(a)));
    }

    @PostMapping("/{id}/suspendre")
    public Mono<ResponseEntity<AnnonceResponse>> suspendre(@PathVariable UUID id,
            @Valid @RequestBody DecisionRequest req, @AuthenticationPrincipal Acteur admin) {
        return moderer.suspendre(id, req.motif(), admin).map(a -> ResponseEntity.ok(AnnonceResponse.from(a)));
    }
}
