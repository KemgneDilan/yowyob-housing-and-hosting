package com.yowyob.hh.adapter.in.web;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import com.yowyob.hh.adapter.in.web.dto.DecisionRequest;
import com.yowyob.hh.adapter.in.web.dto.ReservationResponse;
import com.yowyob.hh.application.port.in.Acteur;
import com.yowyob.hh.application.port.in.TrancherLitigeUseCase;

/** UC16 — permission LITIGE_RESOLVE. */
@RestController
public class AdminLitigeController {

    private final TrancherLitigeUseCase trancher;

    public AdminLitigeController(TrancherLitigeUseCase trancher) {
        this.trancher = trancher;
    }

    @PostMapping("/api/admin/reservations/{id}/trancher")
    @PreAuthorize("hasAuthority('LITIGE_RESOLVE')")
    public Mono<ResponseEntity<ReservationResponse>> trancher(@PathVariable UUID id,
            @Valid @RequestBody DecisionRequest req, @AuthenticationPrincipal Acteur admin) {
        return trancher.trancher(id, req.motif(), admin).map(r -> ResponseEntity.ok(ReservationResponse.from(r)));
    }
}
