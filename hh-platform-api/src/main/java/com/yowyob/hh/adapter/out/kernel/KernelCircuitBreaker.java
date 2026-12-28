package com.yowyob.hh.adapter.out.kernel;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.reactor.circuitbreaker.operator.CircuitBreakerOperator;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;
import com.yowyob.hh.adapter.in.web.KernelApiException;
import com.yowyob.hh.domain.exception.BusinessRuleException;
import com.yowyob.hh.domain.exception.ConflictException;
import com.yowyob.hh.domain.exception.ForbiddenException;
import com.yowyob.hh.domain.exception.NotFoundException;
import com.yowyob.hh.domain.exception.ServiceUnavailableException;

/**
 * Disjoncteur (Resilience4j) devant tous les appels Kernel, et traduction de leurs erreurs dans le
 * vocabulaire du domaine. Seules les pannes (5xx, 429, délai dépassé, connexion refusée) comptent
 * comme échecs ; un refus métier (4xx) n'ouvre pas le disjoncteur. Disjoncteur ouvert = 503
 * immédiat, sans attendre le délai de 10 s des clients générés. Le code d'erreur du Kernel
 * (errorCode) est conservé dans le message.
 */
@Component
public class KernelCircuitBreaker {

    private final CircuitBreaker circuitBreaker;

    public KernelCircuitBreaker(CircuitBreaker kernelResilienceCircuitBreaker) {
        this.circuitBreaker = kernelResilienceCircuitBreaker;
    }

    public <T> Mono<T> call(Mono<T> appel) {
        return appel.transformDeferred(CircuitBreakerOperator.of(circuitBreaker))
                .onErrorMap(KernelCircuitBreaker::traduire);
    }

    /** Vrai si l'erreur traduit une panne du Kernel (comptée par le disjoncteur). */
    public static boolean estPanne(Throwable e) {
        if (e instanceof KernelApiException k) {
            return k.status() >= 500 || k.status() == 429;
        }
        return !(e instanceof WebClientResponseException w) || w.getStatusCode().is5xxServerError();
    }

    static Throwable traduire(Throwable e) {
        if (e instanceof CallNotPermittedException) {
            return new ServiceUnavailableException("Kernel indisponible (disjoncteur ouvert) : réessayez plus tard.", e);
        }
        if (e instanceof KernelApiException k) {
            String code = codeErreur(k);
            String detail = code == null ? "" : " (" + code + ")";
            int s = k.status();
            if (s >= 500 || s == 429) {
                return new ServiceUnavailableException("Kernel indisponible" + detail + ".", e);
            }
            if (s == 401 || s == 403) {
                return new ForbiddenException("Le Kernel a refusé l'accès" + detail + ".", e);
            }
            if (s == 404) {
                return new NotFoundException("Ressource introuvable dans le Kernel" + detail + ".", e);
            }
            if (s == 409) {
                return new ConflictException("Conflit signalé par le Kernel" + detail + ".", e);
            }
            return new BusinessRuleException("Requête refusée par le Kernel" + detail + ".", e);
        }
        if (e instanceof com.yowyob.hh.domain.exception.DomainException) {
            return e;
        }
        return new ServiceUnavailableException("Kernel injoignable.", e);
    }

    /** errorCode de l'enveloppe {success, data, message, errorCode} renvoyée par le Kernel. */
    static String codeErreur(KernelApiException k) {
        if (k.getCause() instanceof WebClientResponseException w) {
            String corps = w.getResponseBodyAsString();
            int i = corps.indexOf("\"errorCode\"");
            if (i >= 0) {
                int debut = corps.indexOf('"', corps.indexOf(':', i) + 1);
                int fin = debut < 0 ? -1 : corps.indexOf('"', debut + 1);
                if (debut >= 0 && fin > debut) {
                    return corps.substring(debut + 1, fin);
                }
            }
        }
        return null;
    }
}
