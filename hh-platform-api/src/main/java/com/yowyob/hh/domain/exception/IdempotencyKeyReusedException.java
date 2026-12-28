package com.yowyob.hh.domain.exception;

/** La clé d'idempotence a déjà produit une réservation : on renvoie celle-ci au lieu d'en créer une. */
public class IdempotencyKeyReusedException extends ConflictException {
    public IdempotencyKeyReusedException(String message, Throwable cause) {
        super(message, cause);
    }
}
