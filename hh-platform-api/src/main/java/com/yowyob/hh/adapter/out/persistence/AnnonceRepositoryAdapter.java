package com.yowyob.hh.adapter.out.persistence;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.out.AnnonceRepositoryPort;
import com.yowyob.hh.domain.enums.StatutAnnonce;
import com.yowyob.hh.domain.model.Annonce;

@Repository
public class AnnonceRepositoryAdapter implements AnnonceRepositoryPort {

    private final AnnonceRepository repository;
    private final R2dbcEntityTemplate template;
    private final JsonColonnes json;

    public AnnonceRepositoryAdapter(AnnonceRepository repository, R2dbcEntityTemplate template, JsonColonnes json) {
        this.repository = repository;
        this.template = template;
        this.json = json;
    }

    @Override
    public Mono<Annonce> save(Annonce annonce) {
        return template.insert(toEntity(annonce)).map(this::toDomain);
    }

    @Override
    public Mono<Annonce> findById(UUID id) {
        return repository.findById(id).map(this::toDomain);
    }

    @Override
    public Flux<Annonce> findByProprietaireId(UUID businessActorId) {
        return repository.findByProprietaireBaIdOrderByCreatedAtDesc(businessActorId).map(this::toDomain);
    }

    @Override
    public Flux<Annonce> findByHebergementId(UUID hebergementId) {
        return repository.findByHebergementId(hebergementId).map(this::toDomain);
    }

    @Override
    public Mono<Integer> updateContenu(Annonce a) {
        return repository.updateContenu(a.id(), a.titre(), a.description(), json.ecrire(a.reglesDeVie()));
    }

    @Override
    public Mono<Integer> updatePhotos(UUID id, List<String> photoRefs, boolean exifPurged) {
        return repository.updatePhotos(id, json.ecrire(photoRefs), exifPurged);
    }

    @Override
    public Mono<Integer> updateStatut(UUID id, Collection<StatutAnnonce> attendus, StatutAnnonce nouveau) {
        return repository.updateStatut(id, noms(attendus), nouveau.name());
    }

    @Override
    public Mono<Integer> updateStatutWithMotif(UUID id, Collection<StatutAnnonce> attendus, StatutAnnonce nouveau,
            String motif) {
        return repository.updateStatutWithMotif(id, noms(attendus), nouveau.name(), motif);
    }

    private static List<String> noms(Collection<StatutAnnonce> statuts) {
        return statuts.stream().map(Enum::name).toList();
    }

    private AnnonceEntity toEntity(Annonce a) {
        return new AnnonceEntity(a.id(), a.reference(), a.proprietaireBaId(), a.titre(), a.description(),
                a.statut().name(), a.exifPurged(), json.ecrire(a.photoRefs()), json.ecrire(a.reglesDeVie()),
                a.motifModeration(), a.createdAt(), a.updatedAt());
    }

    private Annonce toDomain(AnnonceEntity e) {
        return new Annonce(e.id(), e.reference(), e.proprietaireBaId(), e.titre(), e.description(),
                StatutAnnonce.valueOf(e.statut()), Boolean.TRUE.equals(e.exifPurged()), json.textes(e.photoRefs()),
                json.textes(e.reglesDeVie()), e.motifModeration(), e.createdAt(), e.updatedAt());
    }
}
