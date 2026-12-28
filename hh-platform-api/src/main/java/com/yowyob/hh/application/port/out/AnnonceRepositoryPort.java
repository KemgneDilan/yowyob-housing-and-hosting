package com.yowyob.hh.application.port.out;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import com.yowyob.hh.domain.enums.StatutAnnonce;
import com.yowyob.hh.domain.model.Annonce;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface AnnonceRepositoryPort {
    Mono<Annonce> save(Annonce annonce);

    Mono<Annonce> findById(UUID id);

    Flux<Annonce> findByProprietaireId(UUID businessActorId);

    Flux<Annonce> findByHebergementId(UUID hebergementId);

    /** Contenu éditable (titre, description, règles de vie) ; le statut n'y est pas. */
    Mono<Integer> updateContenu(Annonce annonce);

    Mono<Integer> updatePhotos(UUID id, List<String> photoRefs, boolean exifPurged);

    /** Transition conditionnelle : 0 ligne si le statut courant n'est pas dans {@code attendus}. */
    Mono<Integer> updateStatut(UUID id, Collection<StatutAnnonce> attendus, StatutAnnonce nouveau);

    Mono<Integer> updateStatutWithMotif(UUID id, Collection<StatutAnnonce> attendus, StatutAnnonce nouveau,
            String motif);
}
