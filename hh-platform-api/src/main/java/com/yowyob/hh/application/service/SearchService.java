package com.yowyob.hh.application.service;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.StringJoiner;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.in.RechercheQuery;
import com.yowyob.hh.application.port.in.RechercherUseCase;
import com.yowyob.hh.application.port.in.ResultatRecherche;
import com.yowyob.hh.application.port.out.Cache;
import com.yowyob.hh.application.port.out.CritereRecherche;
import com.yowyob.hh.application.port.out.HebergementRepositoryPort;
import com.yowyob.hh.application.port.out.PageRecherche;
import com.yowyob.hh.domain.exception.BusinessRuleException;
import com.yowyob.hh.domain.model.Localisation;
import com.yowyob.hh.domain.model.Periode;
import com.yowyob.hh.domain.model.Reservation;

/**
 * UC1 — Recherche. Une seule requête SQL filtre les hébergements publiés, libres (ni réservation ni
 * blocage actif sur la période) et dans le rayon ; le résultat est mis en cache 60 s dans Redis.
 * La clé de cache est construite explicitement à partir des critères normalisés (pas de hashCode,
 * qui peut entrer en collision).
 */
@Service
public class SearchService implements RechercherUseCase {

    private static final Duration TTL = Duration.ofSeconds(60);
    private static final int TAILLE_MAX = 50;

    private final HebergementRepositoryPort hebergements;
    private final Cache cache;
    private final ReglesPlateforme regles;

    public SearchService(HebergementRepositoryPort hebergements, Cache cache, ReglesPlateforme regles) {
        this.hebergements = hebergements;
        this.cache = cache;
        this.regles = regles;
    }

    @Override
    public Mono<ResultatRecherche> rechercher(RechercheQuery q) {
        Periode periode = new Periode(q.arrivee(), q.depart());
        if (periode.arrivee().isBefore(regles.aujourdhui())) {
            return Mono.error(new BusinessRuleException("L'arrivée ne peut pas être dans le passé."));
        }
        if ((q.latitude() == null) != (q.longitude() == null)) {
            return Mono.error(new BusinessRuleException("Latitude et longitude vont ensemble."));
        }
        int taille = q.taille() <= 0 ? 20 : Math.min(q.taille(), TAILLE_MAX);
        int page = Math.max(q.page(), 0);
        int nb = Math.max(q.nbPersonnes(), 1);
        String cle = cle(q, periode, nb, page, taille);
        return regles.maxNuits()
                .flatMap(max -> periode.nbNuits() > max
                        ? Mono.<ResultatRecherche>error(new BusinessRuleException(
                                "Un séjour dure au plus " + max + " nuits (RG-05)."))
                        : cache.get(cle, ResultatRecherche.class)
                                .onErrorResume(e -> Mono.empty())
                                .switchIfEmpty(Mono.defer(() -> hebergements.searchByCriteria(new CritereRecherche(
                                                q.ville(), q.latitude(), q.longitude(), q.rayonKm(), periode.arrivee(),
                                                periode.depart(), nb, q.budgetMax(), q.type(), taille, page * taille))
                                        .map(p -> assembler(p, periode, page, taille))
                                        .flatMap(r -> cache.setex(cle, TTL, r).onErrorReturn(false).thenReturn(r)))));
    }

    private static ResultatRecherche assembler(PageRecherche p, Periode periode, int page, int taille) {
        BigDecimal nuits = BigDecimal.valueOf(periode.nbNuits());
        return new ResultatRecherche(p.lignes().stream().map(l -> new ResultatRecherche.AnnonceTrouvee(
                        l.annonceId(), l.hebergementId(), l.titre(), l.type(), l.capaciteMax(), l.ville(), l.quartier(),
                        new Localisation(l.ville(), l.quartier(), null, l.latitude(), l.longitude()).positionPublique(),
                        l.contributionBase(), l.contributionBase().multiply(nuits), Reservation.NATURE,
                        Reservation.MENTION_LEGALE, l.photoPrincipale(), l.distanceKm()))
                .toList(), page, taille, p.total());
    }

    private static String cle(RechercheQuery q, Periode p, int nb, int page, int taille) {
        StringJoiner j = new StringJoiner("|", "search:", "");
        j.add(q.ville() == null ? "" : q.ville().trim().toLowerCase())
                .add(String.valueOf(q.latitude())).add(String.valueOf(q.longitude()))
                .add(String.valueOf(q.rayonKm())).add(p.toString()).add(String.valueOf(nb))
                .add(q.budgetMax() == null ? "" : q.budgetMax().toPlainString())
                .add(q.type() == null ? "" : q.type()).add(page + "/" + taille);
        return j.toString();
    }
}
