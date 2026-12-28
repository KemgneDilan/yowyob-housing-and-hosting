package com.yowyob.hh.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import com.yowyob.hh.domain.enums.StatutHebergement;
import com.yowyob.hh.domain.enums.TypeHebergement;
import com.yowyob.hh.domain.exception.BusinessRuleException;

/**
 * Hébergement : la ressource physique réservable. ABSTRAIT (ARCHITECTURE_CONTRACT §2) : la V0 en
 * connaît deux formes ({@link MaisonEntiere}, {@link ChambreHotes}) ; la V1 ajoutera ChambreHotel
 * par une nouvelle sous-classe et un cas dans {@link #reconstituer}, sans toucher au reste.
 * Toute la logique (réservation, calendrier, contribution) ne connaît que ce type abstrait.
 */
public abstract class Hebergement {

    private final HebergementDonnees donnees;

    protected Hebergement(HebergementDonnees donnees) {
        if (donnees.capaciteMax() < 1) {
            throw new BusinessRuleException("La capacité doit être d'au moins une personne.");
        }
        if (donnees.proprietaireBaId() == null) {
            throw new BusinessRuleException("Un hébergement appartient toujours à un BusinessActor.");
        }
        this.donnees = donnees;
    }

    public abstract TypeHebergement type();

    /** Nouvelle instance du même type, sur d'autres données (immuabilité). */
    public abstract Hebergement avec(HebergementDonnees nouvelles);

    /** Fabrique unique : la persistance ne connaît que le type, jamais les sous-classes. */
    public static Hebergement reconstituer(TypeHebergement type, HebergementDonnees donnees) {
        return switch (type) {
            case MAISON_ENTIERE -> new MaisonEntiere(donnees);
            case CHAMBRE_HOTES -> new ChambreHotes(donnees);
            default -> throw new BusinessRuleException("Type d'hébergement « " + type + " » prévu pour la V1.");
        };
    }

    public static Hebergement nouveau(TypeHebergement type, UUID proprietaireBaId, String reference, int capaciteMax,
            UUID adresseId, Localisation localisation, List<Equipement> equipements, Charges charges) {
        Instant now = Instant.now();
        Charges c = charges == null ? Charges.aucune() : charges;
        return reconstituer(type, new HebergementDonnees(UUID.randomUUID(), reference, proprietaireBaId, capaciteMax,
                adresseId, localisation, equipements, c, c.contributionBase(), StatutHebergement.ACTIF, now, now));
    }

    public HebergementDonnees donnees() {
        return donnees;
    }

    public UUID id() {
        return donnees.id();
    }

    public UUID proprietaireBaId() {
        return donnees.proprietaireBaId();
    }

    public int capaciteMax() {
        return donnees.capaciteMax();
    }

    public BigDecimal contributionBase() {
        return donnees.contributionBase();
    }

    public StatutHebergement statut() {
        return donnees.statut();
    }

    public Localisation localisation() {
        return donnees.localisation();
    }

    public boolean estActif() {
        return statut() == StatutHebergement.ACTIF;
    }

    /** RG-08 : seul le propriétaire gère son hébergement. */
    public boolean appartientA(UUID businessActorId) {
        return businessActorId != null && businessActorId.equals(proprietaireBaId());
    }

    /** RG-04 : le nombre de personnes ne dépasse pas la capacité. */
    public boolean peutAccueillir(int nbPersonnes) {
        return nbPersonnes >= 1 && nbPersonnes <= capaciteMax();
    }
}
