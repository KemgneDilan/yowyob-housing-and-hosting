package com.yowyob.hh.adapter.in.web.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import com.yowyob.hh.application.port.in.FicheAnnonce;

/** UC2. positionPublique uniquement : la position exacte n'est jamais exposée avant confirmation. */
public record FicheAnnonceResponse(UUID annonceId, String reference, String titre, String description, String statut,
        List<String> photoRefs, List<String> reglesDeVie, FicheAnnonce.HebergementPublic hebergement,
        List<ContributionResponse> reglesContribution, long nbNuits, BigDecimal participationEstimee, String nature,
        String mentionLegale) {

    public static FicheAnnonceResponse from(FicheAnnonce f) {
        return new FicheAnnonceResponse(f.annonceId(), f.reference(), f.titre(), f.description(), f.statut(),
                f.photoRefs(), f.reglesDeVie(), f.hebergement(),
                f.reglesContribution().stream().map(ContributionResponse::from).toList(), f.nbNuits(),
                f.participationEstimee(), f.nature(), f.mentionLegale());
    }
}
