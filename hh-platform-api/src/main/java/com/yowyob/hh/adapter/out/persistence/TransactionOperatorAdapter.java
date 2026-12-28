package com.yowyob.hh.adapter.out.persistence;

import org.springframework.stereotype.Component;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.out.TransactionOperator;

@Component
public class TransactionOperatorAdapter implements TransactionOperator {

    private final TransactionalOperator operator;

    public TransactionOperatorAdapter(TransactionalOperator operator) {
        this.operator = operator;
    }

    @Override
    public <T> Mono<T> transactional(Mono<T> traitement) {
        return operator.transactional(traitement);
    }
}
