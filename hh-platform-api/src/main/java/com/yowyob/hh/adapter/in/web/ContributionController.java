package com.yowyob.hh.adapter.in.web;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import com.yowyob.hh.adapter.in.web.dto.ContributionRequest;
import com.yowyob.hh.adapter.in.web.dto.ContributionResponse;
import com.yowyob.hh.adapter.in.web.dto.ContributionsRequest;
import com.yowyob.hh.application.port.in.Acteur;
import com.yowyob.hh.application.port.in.ConfigurerContributionsUseCase;

/** UC13 — règles de contribution d'une annonce. */
@RestController
public class ContributionController {

    private final ConfigurerContributionsUseCase configurer;

    public ContributionController(ConfigurerContributionsUseCase configurer) {
        this.configurer = configurer;
    }

    @PostMapping("/api/annonces/{id}/contributions")
    public Mono<ResponseEntity<List<ContributionResponse>>> configurerContributions(@PathVariable UUID id,
            @Valid @RequestBody ContributionsRequest req, @AuthenticationPrincipal Acteur acteur) {
        return configurer.configurer(id, req.regles().stream().map(ContributionRequest::toCommande).toList(), acteur)
                .map(ContributionResponse::from).collectList().map(ResponseEntity::ok);
    }
}
