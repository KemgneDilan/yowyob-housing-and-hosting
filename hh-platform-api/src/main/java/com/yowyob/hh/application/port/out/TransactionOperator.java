package com.yowyob.hh.application.port.out;

import reactor.core.publisher.Mono;

/** Exécute un traitement dans une transaction réactive (adaptateur : TransactionalOperator). */
public interface TransactionOperator {
    <T> Mono<T> transactional(Mono<T> traitement);
}
