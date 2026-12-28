package com.yowyob.hh.adapter.in.web;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import com.yowyob.hh.adapter.in.web.dto.SearchRequest;
import com.yowyob.hh.adapter.in.web.dto.SearchResponse;
import com.yowyob.hh.application.port.in.RechercheQuery;
import com.yowyob.hh.application.port.in.RechercherUseCase;

/** UC1 — public. */
@RestController
public class SearchController {

    private final RechercherUseCase rechercher;

    public SearchController(RechercherUseCase rechercher) {
        this.rechercher = rechercher;
    }

    @GetMapping("/api/search")
    public Mono<ResponseEntity<SearchResponse>> rechercher(@Valid @ModelAttribute SearchRequest r) {
        return rechercher.rechercher(new RechercheQuery(r.ville(), r.lat(), r.lng(), r.rayonKm(), r.arrivee(),
                        r.depart(), r.nbPersonnes() == null ? 1 : r.nbPersonnes(), r.budgetMax(), r.type(),
                        r.page() == null ? 0 : r.page(), r.taille() == null ? 20 : r.taille()))
                .map(res -> ResponseEntity.ok(SearchResponse.from(res)));
    }
}
