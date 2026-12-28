package com.yowyob.hh.adapter.in.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/** UC13 — remplace toutes les règles de l'annonce (liste vide = aucune règle). */
public record ContributionsRequest(@NotNull List<@Valid ContributionRequest> regles) {
}
