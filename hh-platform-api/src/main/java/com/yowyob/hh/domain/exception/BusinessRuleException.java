package com.yowyob.hh.domain.exception;

/** 422 : règle métier non satisfaite (capacité, durée, champs obligatoires…). */
public class BusinessRuleException extends DomainException {
    public BusinessRuleException(String message) {
        super(message);
    }

    public BusinessRuleException(String message, Throwable cause) {
        super(message, cause);
    }
}
