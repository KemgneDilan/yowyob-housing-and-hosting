package com.yowyob.hh.adapter.in.web.dto;

import java.util.List;
import com.yowyob.hh.application.port.in.ResultatRecherche;

public record SearchResponse(List<ResultatRecherche.AnnonceTrouvee> resultats, int page, int taille, long total) {

    public static SearchResponse from(ResultatRecherche r) {
        return new SearchResponse(r.resultats(), r.page(), r.taille(), r.total());
    }
}
