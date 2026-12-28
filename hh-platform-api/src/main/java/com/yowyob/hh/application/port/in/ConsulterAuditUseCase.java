package com.yowyob.hh.application.port.in;

import java.util.Map;
import reactor.core.publisher.Mono;

/** Journal d'audit de la plateforme (administration-core). */
public interface ConsulterAuditUseCase {
    Mono<String> consulter(Map<String, String> filtres);
}
