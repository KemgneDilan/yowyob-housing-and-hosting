package com.yowyob.hh.adapter.in.web;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import com.yowyob.hh.adapter.in.web.dto.RefusRequest;
import com.yowyob.hh.adapter.in.web.dto.ReservationRequest;
import com.yowyob.hh.adapter.in.web.dto.ReservationResponse;
import com.yowyob.hh.application.port.in.Acteur;
import com.yowyob.hh.application.port.in.AnnulerReservationUseCase;
import com.yowyob.hh.application.port.in.DemandeReservation;
import com.yowyob.hh.application.port.in.DemanderReservationUseCase;
import com.yowyob.hh.application.port.in.MesReservationsUseCase;
import com.yowyob.hh.application.port.in.RepondreReservationUseCase;
import com.yowyob.hh.domain.enums.StatutReservation;

/** UC4, UC8, UC5, UC6. */
@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    private final DemanderReservationUseCase demander;
    private final RepondreReservationUseCase repondre;
    private final AnnulerReservationUseCase annuler;
    private final MesReservationsUseCase mes;

    public ReservationController(DemanderReservationUseCase demander, RepondreReservationUseCase repondre,
            AnnulerReservationUseCase annuler, MesReservationsUseCase mes) {
        this.demander = demander;
        this.repondre = repondre;
        this.annuler = annuler;
        this.mes = mes;
    }

    /**
     * UC4 — 201. Une clé d'idempotence rejouée renvoie la MÊME réponse (201, même réservation), avec
     * l'en-tête {@code Idempotent-Replayed: true} : le client peut réessayer sans risque de doublon.
     */
    @PostMapping
    public Mono<ResponseEntity<ReservationResponse>> demander(@Valid @RequestBody ReservationRequest req,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @AuthenticationPrincipal Acteur acteur) {
        String cle = idempotencyKey != null && !idempotencyKey.isBlank() ? idempotencyKey : req.idempotencyKey();
        return demander.demander(new DemandeReservation(req.hebergementId(), req.annonceId(), req.dateArrivee(),
                        req.dateDepart(), req.nbPersonnes(), cle), acteur)
                .map(r -> ResponseEntity.status(HttpStatus.CREATED)
                        .header("Idempotent-Replayed", String.valueOf(r.rejouee()))
                        .body(ReservationResponse.from(r.reservation())));
    }

    @PostMapping("/{id}/accepter")
    public Mono<ResponseEntity<ReservationResponse>> accepter(@PathVariable UUID id,
            @AuthenticationPrincipal Acteur acteur) {
        return repondre.accepter(id, acteur).map(r -> ResponseEntity.ok(ReservationResponse.from(r)));
    }

    @PostMapping("/{id}/refuser")
    public Mono<ResponseEntity<ReservationResponse>> refuser(@PathVariable UUID id,
            @Valid @RequestBody RefusRequest req, @AuthenticationPrincipal Acteur acteur) {
        return repondre.refuser(id, req.motif(), acteur).map(r -> ResponseEntity.ok(ReservationResponse.from(r)));
    }

    @PostMapping("/{id}/cancel")
    public Mono<ResponseEntity<ReservationResponse>> annuler(@PathVariable UUID id,
            @AuthenticationPrincipal Acteur acteur) {
        return annuler.annuler(id, acteur).map(r -> ResponseEntity.ok(ReservationResponse.from(r)));
    }

    @GetMapping("/mes-reservations")
    public Mono<ResponseEntity<List<ReservationResponse>>> mes(
            @RequestParam(required = false) StatutReservation statut, @AuthenticationPrincipal Acteur acteur) {
        return mes.mes(acteur, statut).map(ReservationResponse::from).collectList().map(ResponseEntity::ok);
    }
}
