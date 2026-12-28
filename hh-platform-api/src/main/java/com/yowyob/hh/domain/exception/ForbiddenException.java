package com.yowyob.hh.domain.exception;

/** 403 : l'utilisateur n'a pas le droit d'agir sur cette ressource (RG-08). */
public class ForbiddenException extends DomainException {
    public ForbiddenException(String message) {
        super(message);
    }

    public ForbiddenException(String message, Throwable cause) {
        super(message, cause);
    }
}
