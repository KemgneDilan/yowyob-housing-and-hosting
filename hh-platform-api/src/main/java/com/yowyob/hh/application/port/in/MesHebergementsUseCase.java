package com.yowyob.hh.application.port.in;

import reactor.core.publisher.Mono;

/** UC22 — Tableau de bord des hébergements de l'hôte (carte + tableau). */
public interface MesHebergementsUseCase {
    Mono<TableauDeBord> dashboard(Acteur acteur, String vue);
}
