package com.yowyob.hh.adapter.out.persistence;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import io.r2dbc.spi.Readable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.out.CritereRecherche;
import com.yowyob.hh.application.port.out.HebergementRepositoryPort;
import com.yowyob.hh.application.port.out.PageRecherche;
import com.yowyob.hh.domain.enums.StatutHebergement;
import com.yowyob.hh.domain.enums.TypeHebergement;
import com.yowyob.hh.domain.model.Charges;
import com.yowyob.hh.domain.model.Hebergement;
import com.yowyob.hh.domain.model.HebergementDonnees;
import com.yowyob.hh.domain.model.Localisation;

@Repository
public class HebergementRepositoryAdapter implements HebergementRepositoryPort {

    private final HebergementRepository repository;
    private final R2dbcEntityTemplate template;
    private final DatabaseClient db;
    private final JsonColonnes json;

    public HebergementRepositoryAdapter(HebergementRepository repository, R2dbcEntityTemplate template,
            DatabaseClient db, JsonColonnes json) {
        this.repository = repository;
        this.template = template;
        this.db = db;
        this.json = json;
    }

    @Override
    public Mono<Hebergement> save(Hebergement hebergement) {
        return template.insert(toEntity(hebergement)).map(this::toDomain);
    }

    @Override
    public Mono<Hebergement> findById(UUID id) {
        return repository.findById(id).map(this::toDomain);
    }

    @Override
    public Flux<Hebergement> findByProprietaireId(UUID businessActorId) {
        return repository.findByProprietaireBaIdOrderByCreatedAtDesc(businessActorId).map(this::toDomain);
    }

    @Override
    public Mono<Integer> update(Hebergement hebergement) {
        return template.update(toEntity(hebergement)).thenReturn(1);
    }

    @Override
    public Mono<Integer> updateCapacite(UUID id, int capacite) {
        return repository.updateCapacite(id, capacite);
    }

    @Override
    public Mono<Integer> updateCharges(UUID id, Charges c, BigDecimal contributionBase) {
        return repository.updateCharges(id, c.eau(), c.electricite(), c.internet(), c.menage(), c.nuitsOuvrables(),
                contributionBase);
    }

    @Override
    public Mono<Integer> updateStatut(UUID id, StatutHebergement attendu, StatutHebergement nouveau) {
        return repository.updateStatut(id, attendu.name(), nouveau.name());
    }

    /**
     * UC1 en une requête : annonces PUBLIEE d'hébergements ACTIF, capacité suffisante, sans réservation
     * ni blocage actif chevauchant la période, filtre ville / rayon (ST_DWithin sur l'index GiST) /
     * budget, total par fonction fenêtre. Le budget porte sur la participation estimée (base × nuits).
     */
    @Override
    public Mono<PageRecherche> searchByCriteria(CritereRecherche c) {
        StringBuilder sql = new StringBuilder("""
                SELECT a.id AS annonce_id, h.id AS hebergement_id, a.titre, h.type, h.capacite_max, h.ville,
                       h.quartier, h.latitude, h.longitude, h.contribution_base,
                       a.photo_refs ->> 0 AS photo_principale, %s AS distance_km,
                       COUNT(*) OVER () AS total
                FROM annonce a
                JOIN annonce_hebergement ah ON ah.annonce_id = a.id
                JOIN hebergement h ON h.id = ah.hebergement_id
                WHERE a.statut = 'PUBLIEE' AND h.statut = 'ACTIF' AND h.capacite_max >= :nb
                  AND NOT EXISTS (SELECT 1 FROM reservation r WHERE r.hebergement_id = h.id
                        AND r.statut IN ('EN_ATTENTE','CONFIRMEE','TERMINEE')
                        AND r.sejour && daterange(:arrivee, :depart, '[)'))
                  AND NOT EXISTS (SELECT 1 FROM blocage b WHERE b.hebergement_id = h.id AND b.statut = 'ACTIF'
                        AND b.periode && daterange(:arrivee, :depart, '[)'))
                """.formatted(c.latitude() != null
                ? "ST_Distance(h.localisation_gps, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography) / 1000.0"
                : "NULL::double precision"));
        List<UnaryOperator<DatabaseClient.GenericExecuteSpec>> binds = new ArrayList<>();
        if (c.ville() != null && !c.ville().isBlank()) {
            sql.append(" AND lower(h.ville) = lower(:ville)");
            binds.add(s -> s.bind("ville", c.ville().trim()));
        }
        if (c.type() != null && !c.type().isBlank()) {
            sql.append(" AND h.type = :type");
            binds.add(s -> s.bind("type", c.type()));
        }
        if (c.latitude() != null) {
            sql.append(" AND ST_DWithin(h.localisation_gps, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography,"
                    + " :rayon)");
            binds.add(s -> s.bind("lat", c.latitude()).bind("lng", c.longitude())
                    .bind("rayon", (c.rayonKm() == null ? 10.0 : c.rayonKm()) * 1000.0));
        }
        if (c.budgetMax() != null) {
            sql.append(" AND h.contribution_base * (:depart::date - :arrivee::date) <= :budget");
            binds.add(s -> s.bind("budget", c.budgetMax()));
        }
        sql.append(c.latitude() != null ? " ORDER BY distance_km, a.created_at DESC" : " ORDER BY a.created_at DESC");
        sql.append(" LIMIT :limit OFFSET :offset");

        DatabaseClient.GenericExecuteSpec spec = db.sql(sql.toString())
                .bind("nb", c.nbPersonnes())
                .bind("arrivee", c.arrivee())
                .bind("depart", c.depart())
                .bind("limit", c.limit())
                .bind("offset", c.offset());
        for (var b : binds) {
            spec = b.apply(spec);
        }
        return spec.map(this::ligne).all().collectList().map(lignes -> new PageRecherche(
                lignes.stream().map(LigneTotal::ligne).toList(),
                lignes.isEmpty() ? 0 : lignes.get(0).total()));
    }

    private record LigneTotal(PageRecherche.Ligne ligne, long total) {
    }

    private LigneTotal ligne(Readable row) {
        return new LigneTotal(new PageRecherche.Ligne(
                row.get("annonce_id", UUID.class), row.get("hebergement_id", UUID.class),
                row.get("titre", String.class), row.get("type", String.class),
                row.get("capacite_max", Integer.class), row.get("ville", String.class),
                row.get("quartier", String.class), row.get("latitude", Double.class),
                row.get("longitude", Double.class), row.get("contribution_base", BigDecimal.class),
                row.get("photo_principale", String.class), row.get("distance_km", Double.class)),
                row.get("total", Long.class));
    }

    HebergementEntity toEntity(Hebergement h) {
        HebergementDonnees d = h.donnees();
        Localisation l = d.localisation();
        Charges c = d.charges();
        return new HebergementEntity(d.id(), d.reference(), d.proprietaireBaId(), h.type().name(), d.capaciteMax(),
                d.adresseId(), l.ville(), l.quartier(), l.pointRepere(), l.latitude(), l.longitude(),
                json.ecrire(d.equipements()), c.eau(), c.electricite(), c.internet(), c.menage(), c.nuitsOuvrables(),
                d.contributionBase(), d.statut().name(), d.createdAt(), d.updatedAt());
    }

    Hebergement toDomain(HebergementEntity e) {
        HebergementDonnees d = new HebergementDonnees(e.id(), e.reference(), e.proprietaireBaId(), e.capaciteMax(),
                e.adresseId(), new Localisation(e.ville(), e.quartier(), e.pointRepere(), e.latitude(), e.longitude()),
                json.equipements(e.equipements()),
                new Charges(e.chargesEau(), e.chargesElectricite(), e.chargesInternet(), e.chargesMenage(),
                        e.nuitsOuvrables()),
                e.contributionBase(), StatutHebergement.valueOf(e.statut()), e.createdAt(), e.updatedAt());
        return Hebergement.reconstituer(TypeHebergement.valueOf(e.type()), d);
    }
}
