package com.yowyob.hh.adapter.out.persistence;

import io.r2dbc.spi.R2dbcException;

/** Lecture des codes SQLSTATE dans la chaîne des causes d'une erreur R2DBC. */
final class PersistenceErrors {

    /** 23P01 : contrainte EXCLUDE ou trigger de contrôle croisé (invariant I1). */
    static final String EXCLUSION_VIOLATION = "23P01";
    static final String UNIQUE_VIOLATION = "23505";

    private PersistenceErrors() {
    }

    static boolean estChevauchement(Throwable erreur) {
        return EXCLUSION_VIOLATION.equals(sqlState(erreur));
    }

    static boolean estDoublon(Throwable erreur, String contrainte) {
        return UNIQUE_VIOLATION.equals(sqlState(erreur)) && messages(erreur).contains(contrainte);
    }

    private static String sqlState(Throwable erreur) {
        for (Throwable t = erreur; t != null; t = t.getCause()) {
            if (t instanceof R2dbcException r && r.getSqlState() != null) {
                return r.getSqlState();
            }
        }
        return null;
    }

    private static String messages(Throwable erreur) {
        StringBuilder sb = new StringBuilder();
        for (Throwable t = erreur; t != null; t = t.getCause()) {
            sb.append(t.getMessage()).append(' ');
        }
        return sb.toString();
    }
}
