package com.yowyob.hh.adapter.out.persistence;

import java.util.UUID;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.out.AnnonceHebergementRepositoryPort;

/**
 * Liaison annonce ↔ hébergement. Spring Data ne gère pas les clés composites : SQL explicite.
 * L'index unique idx_annonce_unique_heb garantit la règle V0 « une annonce = un hébergement ».
 */
@Repository
public class AnnonceHebergementRepository implements AnnonceHebergementRepositoryPort {

    private final DatabaseClient db;

    public AnnonceHebergementRepository(DatabaseClient db) {
        this.db = db;
    }

    @Override
    public Mono<Void> save(UUID annonceId, UUID hebergementId) {
        return db.sql("INSERT INTO annonce_hebergement (annonce_id, hebergement_id) VALUES (:a, :h)")
                .bind("a", annonceId).bind("h", hebergementId).then();
    }

    @Override
    public Flux<UUID> findHebergementIdsByAnnonceId(UUID annonceId) {
        return db.sql("SELECT hebergement_id FROM annonce_hebergement WHERE annonce_id = :a")
                .bind("a", annonceId).map(row -> row.get("hebergement_id", UUID.class)).all();
    }

    @Override
    public Flux<UUID> findAnnonceIdsByHebergementId(UUID hebergementId) {
        return db.sql("SELECT annonce_id FROM annonce_hebergement WHERE hebergement_id = :h")
                .bind("h", hebergementId).map(row -> row.get("annonce_id", UUID.class)).all();
    }

    @Override
    public Mono<Void> deleteByAnnonceId(UUID annonceId) {
        return db.sql("DELETE FROM annonce_hebergement WHERE annonce_id = :a").bind("a", annonceId).then();
    }

    @Override
    public Mono<Void> deleteByHebergementId(UUID hebergementId) {
        return db.sql("DELETE FROM annonce_hebergement WHERE hebergement_id = :h").bind("h", hebergementId).then();
    }
}
