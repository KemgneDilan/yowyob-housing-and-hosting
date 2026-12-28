package com.yowyob.hh.application.service;

import java.time.Duration;
import java.util.function.Function;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.out.Cache;
import com.yowyob.hh.application.port.out.TransactionOperator;
import com.yowyob.hh.domain.exception.ConflictException;

/**
 * Invariant I8 : une même clé d'idempotence ne produit qu'un seul effet.
 * <ol>
 *   <li>SET NX de la clé dans Redis (24 h) avec la valeur « EN_COURS » ;</li>
 *   <li>clé neuve : l'action s'exécute dans une transaction ; en cas de succès la clé mémorise un
 *       jeton du résultat (son identifiant), en cas d'échec elle est supprimée pour permettre un
 *       nouvel essai ;</li>
 *   <li>clé connue : on relit le résultat d'origine (rejoué), ou 409 si le premier traitement est
 *       encore en cours.</li>
 * </ol>
 * Si Redis est indisponible, l'action s'exécute quand même : la contrainte UNIQUE en base reste le
 * filet de sécurité. Le résultat indique s'il est rejoué, pour ne pas republier d'événement.
 */
@Service
public class IdempotencyService {

    private static final Logger LOGGER = LoggerFactory.getLogger(IdempotencyService.class);
    private static final Duration TTL = Duration.ofHours(24);
    private static final String EN_COURS = "EN_COURS";

    private final Cache cache;
    private final TransactionOperator tx;

    public IdempotencyService(Cache cache, TransactionOperator tx) {
        this.cache = cache;
        this.tx = tx;
    }

    public record Resultat<T>(T valeur, boolean rejoue) {
    }

    public <T> Mono<Resultat<T>> executeIdempotent(String key, Supplier<Mono<T>> action, Function<T, String> jeton,
            Function<String, Mono<T>> relecture) {
        String cle = "idem:" + key;
        return cache.setIfAbsent(cle, EN_COURS, TTL)
                .onErrorResume(e -> {
                    LOGGER.warn("Redis indisponible pour l'idempotence ({}) : repli sur la contrainte UNIQUE", e.toString());
                    return Mono.just(Boolean.TRUE);
                })
                .flatMap(neuve -> neuve
                        ? executer(cle, action, jeton)
                        : rejouer(cle, relecture));
    }

    private <T> Mono<Resultat<T>> executer(String cle, Supplier<Mono<T>> action, Function<T, String> jeton) {
        return tx.transactional(Mono.defer(action))
                .flatMap(valeur -> cache.setRaw(cle, jeton.apply(valeur), TTL)
                        .onErrorReturn(Boolean.FALSE)
                        .thenReturn(new Resultat<>(valeur, false)))
                .onErrorResume(e -> cache.evict(cle).onErrorResume(x -> Mono.empty()).then(Mono.error(e)));
    }

    private <T> Mono<Resultat<T>> rejouer(String cle, Function<String, Mono<T>> relecture) {
        return cache.getRaw(cle)
                .flatMap(valeur -> EN_COURS.equals(valeur)
                        ? Mono.<Resultat<T>>error(new ConflictException(
                                "Une requête identique est déjà en cours de traitement."))
                        : relecture.apply(valeur).map(v -> new Resultat<>(v, true)))
                .switchIfEmpty(Mono.error(new ConflictException(
                        "Requête déjà traitée mais résultat introuvable : réessayez avec une nouvelle clé.")));
    }
}
