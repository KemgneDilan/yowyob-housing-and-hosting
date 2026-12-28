package com.yowyob.hh.domain.event;

/** Événements métier publiés sur Kafka, rangés par famille (= sujet). */
public enum TypeEvenement {
    ReservationCreated(Famille.RESERVATION),
    ReservationAccepted(Famille.RESERVATION),
    ReservationRefused(Famille.RESERVATION),
    ReservationCancelledByInvite(Famille.RESERVATION),
    ReservationCancelledByAdmin(Famille.RESERVATION),
    ReservationExpired(Famille.RESERVATION),
    ReservationTerminee(Famille.RESERVATION),
    AnnonceCreee(Famille.ANNONCE),
    AnnonceSoumise(Famille.ANNONCE),
    AnnoncePubliee(Famille.ANNONCE),
    AnnonceRejetee(Famille.ANNONCE),
    AnnonceSuspendue(Famille.ANNONCE),
    AnnonceArchivee(Famille.ANNONCE),
    AnnonceMasquee(Famille.ANNONCE),
    AnnonceRepubliee(Famille.ANNONCE),
    AnnonceModifiee(Famille.ANNONCE),
    AnnoncePhotosModifiees(Famille.ANNONCE),
    ContributionReglesConfigurees(Famille.ANNONCE),
    HebergementCree(Famille.HEBERGEMENT),
    HebergementModifie(Famille.HEBERGEMENT),
    HebergementChargesModifiees(Famille.HEBERGEMENT),
    HebergementRetire(Famille.HEBERGEMENT),
    BlocageCree(Famille.HEBERGEMENT),
    BlocageTermine(Famille.HEBERGEMENT);

    public enum Famille { RESERVATION, ANNONCE, HEBERGEMENT, NOTIFICATION }

    private final Famille famille;

    TypeEvenement(Famille famille) {
        this.famille = famille;
    }

    public Famille famille() {
        return famille;
    }
}
