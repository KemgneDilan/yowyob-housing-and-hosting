package com.yowyob.hh.adapter.out.persistence;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.out.ContributionRepositoryPort;
import com.yowyob.hh.domain.enums.TypeContribution;
import com.yowyob.hh.domain.model.RegleContribution;

@Repository
public class ContributionRepositoryAdapter implements ContributionRepositoryPort {

    private final ContributionRepository repository;
    private final R2dbcEntityTemplate template;

    public ContributionRepositoryAdapter(ContributionRepository repository, R2dbcEntityTemplate template) {
        this.repository = repository;
        this.template = template;
    }

    @Override
    public Flux<RegleContribution> saveAll(List<RegleContribution> regles) {
        return Flux.fromIterable(regles).concatMap(r -> template.insert(toEntity(r))).map(this::toDomain);
    }

    @Override
    public Flux<RegleContribution> findByAnnonceId(UUID annonceId) {
        return repository.findByAnnonceIdOrderByPrioriteDesc(annonceId).map(this::toDomain);
    }

    @Override
    public Flux<RegleContribution> findApplicable(UUID annonceId, LocalDate jour) {
        return repository.findApplicable(annonceId, jour).map(this::toDomain);
    }

    @Override
    public Mono<Void> deleteByAnnonceId(UUID annonceId) {
        return repository.deleteByAnnonceId(annonceId).then();
    }

    private ContributionEntity toEntity(RegleContribution r) {
        return new ContributionEntity(r.id(), r.annonceId(), r.type().name(), r.montantParNuit(), r.debut(), r.fin(),
                r.priorite());
    }

    private RegleContribution toDomain(ContributionEntity e) {
        return new RegleContribution(e.id(), e.annonceId(), TypeContribution.valueOf(e.type()), e.montantParNuit(),
                e.debut(), e.fin(), e.priorite() == null ? 0 : e.priorite());
    }
}
