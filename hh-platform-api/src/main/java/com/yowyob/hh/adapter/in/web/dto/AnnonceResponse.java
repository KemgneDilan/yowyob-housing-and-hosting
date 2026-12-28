package com.yowyob.hh.adapter.in.web.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import com.yowyob.hh.domain.model.Annonce;

public record AnnonceResponse(UUID id, String reference, String titre, String description, String statut,
        boolean exifPurged, List<String> photoRefs, List<String> reglesDeVie, String motifModeration,
        UUID hebergementId, String typeHebergement, Instant createdAt, Instant updatedAt) {

    public static AnnonceResponse from(Annonce a) {
        return from(a, null, null);
    }

    public static AnnonceResponse from(Annonce a, UUID hebergementId, String type) {
        return new AnnonceResponse(a.id(), a.reference(), a.titre(), a.description(), a.statut().name(),
                a.exifPurged(), a.photoRefs(), a.reglesDeVie(), a.motifModeration(), hebergementId, type,
                a.createdAt(), a.updatedAt());
    }
}
