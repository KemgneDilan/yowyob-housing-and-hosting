package com.yowyob.hh.domain.exception;

/** Racine des erreurs métier : chaque sous-classe correspond à un statut HTTP (ApiExceptionHandler). */
public abstract class DomainException extends RuntimeException {
    protected DomainException(String message) {
        super(message);
    }

    protected DomainException(String message, Throwable cause) {
        super(message, cause);
    }
}
