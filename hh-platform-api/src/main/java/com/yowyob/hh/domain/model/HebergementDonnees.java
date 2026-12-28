package com.yowyob.hh.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import com.yowyob.hh.domain.enums.StatutHebergement;

/**
 * État commun à tous les hébergements. Immuable : chaque modification produit une copie
 * ({@code avec...}), ce qui garde le domaine sans effet de bord.
 */
public record HebergementDonnees(UUID id, String reference, UUID proprietaireBaId, int capaciteMax,
        UUID adresseId, Localisation localisation, List<Equipement> equipements, Charges charges,
        BigDecimal contributionBase, StatutHebergement statut, Instant createdAt, Instant updatedAt) {

    public HebergementDonnees {
        localisation = localisation == null ? Localisation.vide() : localisation;
        equipements = equipements == null ? List.of() : List.copyOf(equipements);
        charges = charges == null ? Charges.aucune() : charges;
        contributionBase = contributionBase == null ? charges.contributionBase() : contributionBase;
        statut = statut == null ? StatutHebergement.ACTIF : statut;
    }

    public HebergementDonnees avecCapacite(int capacite) {
        return new HebergementDonnees(id, reference, proprietaireBaId, capacite, adresseId, localisation,
                equipements, charges, contributionBase, statut, createdAt, Instant.now());
    }

    public HebergementDonnees avecCharges(Charges nouvelles) {
        return new HebergementDonnees(id, reference, proprietaireBaId, capaciteMax, adresseId, localisation,
                equipements, nouvelles, nouvelles.contributionBase(), statut, createdAt, Instant.now());
    }

    public HebergementDonnees avecLocalisation(Localisation nouvelle, UUID nouvelleAdresseId) {
        return new HebergementDonnees(id, reference, proprietaireBaId, capaciteMax, nouvelleAdresseId,
                nouvelle, equipements, charges, contributionBase, statut, createdAt, Instant.now());
    }

    public HebergementDonnees avecEquipements(List<Equipement> nouveaux) {
        return new HebergementDonnees(id, reference, proprietaireBaId, capaciteMax, adresseId, localisation,
                nouveaux, charges, contributionBase, statut, createdAt, Instant.now());
    }
}
