package com.yowyob.hh.adapter.out.persistence;

import java.util.UUID;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.out.BlocageRepositoryPort;
import com.yowyob.hh.domain.enums.StatutBlocage;
import com.yowyob.hh.domain.enums.TypeBlocage;
import com.yowyob.hh.domain.exception.ConflictException;
import com.yowyob.hh.domain.model.Blocage;
import com.yowyob.hh.domain.model.Periode;

@Repository
public class BlocageRepositoryAdapter implements BlocageRepositoryPort {

    private final BlocageRepository repository;
    private final R2dbcEntityTemplate template;

    public BlocageRepositoryAdapter(BlocageRepository repository, R2dbcEntityTemplate template) {
        this.repository = repository;
        this.template = template;
    }

    @Override
    public Mono<Blocage> save(Blocage b) {
        return template.insert(toEntity(b)).map(this::toDomain)
                .onErrorMap(PersistenceErrors::estChevauchement,
                        e -> new ConflictException("Ces dates chevauchent une réservation ou un autre blocage.", e));
    }

    @Override
    public Mono<Blocage> findById(UUID id) {
        return repository.findById(id).map(this::toDomain);
    }

    @Override
    public Flux<Blocage> findActifsByHebergement(UUID hebergementId, Periode periode) {
        return (periode == null
                ? repository.findActifsByHebergementId(hebergementId)
                : repository.findActifsSurPeriode(hebergementId, periode.arrivee(), periode.depart()))
                .map(this::toDomain);
    }

    @Override
    public Flux<Blocage> findActifByHebergementAndType(UUID hebergementId, TypeBlocage type) {
        return repository.findActifByHebergementAndType(hebergementId, type.name()).map(this::toDomain);
    }

    @Override
    public Mono<Integer> terminer(UUID id) {
        return repository.terminer(id);
    }

    private BlocageEntity toEntity(Blocage b) {
        return new BlocageEntity(b.id(), b.reference(), b.hebergementId(), b.periode().arrivee(), b.periode().depart(),
                b.type().name(), b.statut().name(), b.createdAt(), b.termineeAt());
    }

    private Blocage toDomain(BlocageEntity e) {
        return new Blocage(e.id(), e.reference(), e.hebergementId(), new Periode(e.dateDebut(), e.dateFin()),
                TypeBlocage.valueOf(e.type()), StatutBlocage.valueOf(e.statut()), e.createdAt(), e.termineeAt());
    }
}
