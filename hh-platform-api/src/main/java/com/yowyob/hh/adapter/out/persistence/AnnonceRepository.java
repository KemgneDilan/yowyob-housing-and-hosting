package com.yowyob.hh.adapter.out.persistence;

import io.r2dbc.postgresql.codec.Json;
import java.util.Collection;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface AnnonceRepository extends ReactiveCrudRepository<AnnonceEntity, UUID> {

    Flux<AnnonceEntity> findByProprietaireBaIdOrderByCreatedAtDesc(UUID proprietaireBaId);

    @Query("SELECT a.* FROM annonce a JOIN annonce_hebergement ah ON ah.annonce_id = a.id "
            + "WHERE ah.hebergement_id = :hebergementId ORDER BY a.created_at DESC")
    Flux<AnnonceEntity> findByHebergementId(UUID hebergementId);

    @Modifying
    @Query("UPDATE annonce SET titre = :titre, description = :description, regles_de_vie = :reglesDeVie, "
            + "updated_at = NOW() WHERE id = :id")
    Mono<Integer> updateContenu(UUID id, String titre, String description, Json reglesDeVie);

    @Modifying
    @Query("UPDATE annonce SET photo_refs = :photoRefs, exif_purged = :exifPurged, updated_at = NOW() WHERE id = :id")
    Mono<Integer> updatePhotos(UUID id, Json photoRefs, boolean exifPurged);

    /** Transition conditionnelle (WHERE statut) : 0 ligne = transition impossible depuis l'état courant. */
    @Modifying
    @Query("UPDATE annonce SET statut = :nouveau, updated_at = NOW() WHERE id = :id AND statut IN (:attendus)")
    Mono<Integer> updateStatut(UUID id, Collection<String> attendus, String nouveau);

    @Modifying
    @Query("UPDATE annonce SET statut = :nouveau, motif_moderation = :motif, updated_at = NOW() "
            + "WHERE id = :id AND statut IN (:attendus)")
    Mono<Integer> updateStatutWithMotif(UUID id, Collection<String> attendus, String nouveau, String motif);
}
