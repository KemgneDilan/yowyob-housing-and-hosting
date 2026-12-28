package com.yowyob.hh.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import com.yowyob.hh.domain.enums.StatutAnnonce;
import com.yowyob.hh.domain.exception.BusinessRuleException;

/**
 * Annonce : la vitrine publiée d'un ou plusieurs hébergements (V0 : un seul). Les photos sont des
 * identifiants file-core ; {@code exifPurged} atteste qu'elles ont toutes été nettoyées (I6).
 */
public record Annonce(UUID id, String reference, UUID proprietaireBaId, String titre, String description,
        StatutAnnonce statut, boolean exifPurged, List<String> photoRefs, List<String> reglesDeVie,
        String motifModeration, Instant createdAt, Instant updatedAt) {

    public Annonce {
        if (proprietaireBaId == null) {
            throw new BusinessRuleException("Une annonce appartient toujours à un BusinessActor.");
        }
        if (titre == null || titre.isBlank()) {
            throw new BusinessRuleException("Le titre de l'annonce est obligatoire.");
        }
        titre = titre.trim();
        photoRefs = photoRefs == null ? List.of() : List.copyOf(photoRefs);
        reglesDeVie = reglesDeVie == null ? List.of() : List.copyOf(reglesDeVie);
    }

    public static Annonce brouillon(UUID proprietaireBaId, String reference, String titre, String description,
            List<String> photoRefs, List<String> reglesDeVie) {
        Instant now = Instant.now();
        // Aucune photo = rien à purger : l'attestation est vraie. Toute photo passe par la purge.
        return new Annonce(UUID.randomUUID(), reference, proprietaireBaId, titre, description,
                StatutAnnonce.BROUILLON, true, photoRefs, reglesDeVie, null, now, now);
    }

    public boolean appartientA(UUID businessActorId) {
        return businessActorId != null && businessActorId.equals(proprietaireBaId);
    }

    /** RG-10 : contenu minimal exigé avant soumission à la modération. */
    public void verifierPublicable() {
        if (description == null || description.isBlank()) {
            throw new BusinessRuleException("La description est obligatoire pour soumettre l'annonce (RG-10).");
        }
        if (!exifPurged) {
            throw new BusinessRuleException("Les photos doivent être purgées de leurs métadonnées (I6).");
        }
    }

    public Annonce avecContenu(String nouveauTitre, String nouvelleDescription, List<String> nouvellesRegles) {
        return new Annonce(id, reference, proprietaireBaId, nouveauTitre, nouvelleDescription, statut, exifPurged,
                photoRefs, nouvellesRegles, motifModeration, createdAt, Instant.now());
    }

    public Annonce avecStatut(StatutAnnonce nouveau) {
        return new Annonce(id, reference, proprietaireBaId, titre, description, nouveau, exifPurged, photoRefs,
                reglesDeVie, motifModeration, createdAt, Instant.now());
    }

    public Annonce avecPhotos(List<String> nouvelles) {
        return new Annonce(id, reference, proprietaireBaId, titre, description, statut, true, nouvelles,
                reglesDeVie, motifModeration, createdAt, Instant.now());
    }
}
