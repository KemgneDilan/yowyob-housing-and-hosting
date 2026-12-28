package com.yowyob.hh.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.reactive.TransactionalOperator;

/**
 * Transactions réactives explicites : {@link TransactionalOperator} enveloppe un Mono/Flux.
 * Aucune annotation {@code @Transactional} dans le projet (ARCHITECTURE_CONTRACT §4).
 */
@Configuration
public class TransactionConfig {

    @Bean
    public TransactionalOperator transactionalOperator(ReactiveTransactionManager transactionManager) {
        return TransactionalOperator.create(transactionManager);
    }
}
