package com.yowyob.hh.application.service;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.in.Acteur;
import com.yowyob.hh.application.port.in.MesHebergementsUseCase;
import com.yowyob.hh.application.port.in.TableauDeBord;
import com.yowyob.hh.application.port.out.AnnonceRepositoryPort;
import com.yowyob.hh.application.port.out.Cache;
import com.yowyob.hh.application.port.out.HebergementRepositoryPort;
import com.yowyob.hh.domain.enums.StatutAnnonce;
import com.yowyob.hh.domain.enums.StatutHebergement;
import com.yowyob.hh.domain.model.Annonce;
import com.yowyob.hh.domain.model.Hebergement;
import com.yowyob.hh.domain.model.Localisation;

/** UC22 — Tableau de bord « Mes hébergements » (carte + tableau), mis en cache 30 s. */
@Service
public class HebergementDashboardService implements MesHebergementsUseCase {

    private static final Duration TTL = Duration.ofSeconds(30);
    private static final List<String> VUES = List.of("carte", "tableau", "tout");

    private final HebergementRepositoryPort hebergements;
    private final AnnonceRepositoryPort annonces;
    private final BusinessActorResolver businessActors;
    private final Cache cache;

    public HebergementDashboardService(HebergementRepositoryPort hebergements, AnnonceRepositoryPort annonces,
            BusinessActorResolver businessActors, Cache cache) {
        this.hebergements = hebergements;
        this.annonces = annonces;
        this.businessActors = businessActors;
        this.cache = cache;
    }

    @Override
    public Mono<TableauDeBord> dashboard(Acteur acteur, String vue) {
        String v = vue == null || !VUES.contains(vue.toLowerCase()) ? "tout" : vue.toLowerCase();
        return businessActors.hebergeur(acteur).flatMap(ba -> {
            String cle = "dashboard:" + ba + ":" + v;
            return cache.get(cle, TableauDeBord.class)
                    .onErrorResume(e -> Mono.empty())
                    .switchIfEmpty(Mono.defer(() -> construire(ba, v)
                            .flatMap(t -> cache.setex(cle, TTL, t).onErrorReturn(false).thenReturn(t))));
        });
    }

    private Mono<TableauDeBord> construire(UUID ba, String vue) {
        return hebergements.findByProprietaireId(ba)
                .concatMap(h -> annonces.findByHebergementId(h.id())
                        .filter(a -> a.statut() != StatutAnnonce.ARCHIVEE)
                        .next()
                        .map(a -> new Paire(h, a))
                        .defaultIfEmpty(new Paire(h, null)))
                .collectList()
                .map(paires -> new TableauDeBord(
                        vue.equals("tableau") ? List.of() : paires.stream()
                                .filter(p -> p.h().localisation().aDesCoordonnees())
                                .map(HebergementDashboardService::marqueur).toList(),
                        vue.equals("carte") ? List.of() : paires.stream()
                                .map(HebergementDashboardService::ligne).toList()));
    }

    private record Paire(Hebergement h, Annonce a) {
    }

    private static TableauDeBord.MarqueurCarte marqueur(Paire p) {
        Localisation.Position pos = p.h().localisation().positionArrondie(2);
        return new TableauDeBord.MarqueurCarte(p.h().id(), pos.latitude(), pos.longitude(), p.h().statut().name(),
                p.a() != null && p.a().statut() == StatutAnnonce.PUBLIEE);
    }

    private static TableauDeBord.LigneTableau ligne(Paire p) {
        Hebergement h = p.h();
        boolean active = p.a() != null && p.a().statut() == StatutAnnonce.PUBLIEE;
        List<String> actions = h.statut() == StatutHebergement.ACTIF
                ? List.of("MODIFIER", "CHARGES", "BLOQUER_DATES", "CALENDRIER", "RETIRER")
                : List.of("CALENDRIER");
        return new TableauDeBord.LigneTableau(h.id(), h.donnees().reference(), h.type().name(), h.capaciteMax(),
                h.statut().name(), active, p.a() == null ? null : p.a().id(),
                p.a() == null ? null : p.a().statut().name(), actions);
    }

    /** Toute modification d'un hébergement ou d'une annonce de l'hôte invalide son tableau de bord. */
    static Mono<Void> invalider(Cache cache, UUID ba) {
        return cache.evict(VUES.stream().map(v -> "dashboard:" + ba + ":" + v).toArray(String[]::new))
                .onErrorResume(e -> Mono.empty());
    }
}
