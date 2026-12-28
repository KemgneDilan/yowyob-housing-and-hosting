package com.yowyob.hh.application.service;

import java.util.Map;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.in.ConsulterAuditUseCase;
import com.yowyob.hh.application.port.out.AdminClient;

/** Journal d'audit : lu dans administration-core, jamais recopié par H&H. */
@Service
public class AuditService implements ConsulterAuditUseCase {

    private final AdminClient adminClient;

    public AuditService(AdminClient adminClient) {
        this.adminClient = adminClient;
    }

    @Override
    public Mono<String> consulter(Map<String, String> filtres) {
        return adminClient.consulterAudit(filtres == null ? Map.of() : filtres);
    }
}
