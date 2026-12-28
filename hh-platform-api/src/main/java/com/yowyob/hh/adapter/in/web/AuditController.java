package com.yowyob.hh.adapter.in.web;

import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.in.ConsulterAuditUseCase;

/** Journal d'audit (administration-core), relayé tel quel. */
@RestController
public class AuditController {

    private final ConsulterAuditUseCase audit;

    public AuditController(ConsulterAuditUseCase audit) {
        this.audit = audit;
    }

    @GetMapping(path = "/api/admin/audit", produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('AUDIT_READ', 'ANNOUNCE_MODERATE', 'LITIGE_RESOLVE')")
    public Mono<ResponseEntity<String>> consulter(@RequestParam Map<String, String> filters) {
        return audit.consulter(filters).map(ResponseEntity::ok);
    }
}
