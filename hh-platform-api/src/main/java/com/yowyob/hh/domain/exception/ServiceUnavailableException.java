package com.yowyob.hh.domain.exception;

/** 503 : dépendance indisponible (Kernel, disjoncteur ouvert). */
public class ServiceUnavailableException extends DomainException {
    public ServiceUnavailableException(String message) {
        super(message);
    }

    public ServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
