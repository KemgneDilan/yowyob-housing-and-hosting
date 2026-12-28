package com.yowyob.hh.domain.exception;

/** 409 : état incompatible (dates déjà prises, transition impossible, demande déjà traitée). */
public class ConflictException extends DomainException {
    public ConflictException(String message) {
        super(message);
    }

    public ConflictException(String message, Throwable cause) {
        super(message, cause);
    }
}
