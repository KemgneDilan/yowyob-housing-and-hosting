package com.yowyob.hh.adapter.in.web.dto;

import java.util.List;
import com.yowyob.hh.application.port.in.TableauDeBord;

/** UC22 — marqueurs de carte (GPS arrondi à 2 décimales) et lignes du tableau. */
public record DashboardResponse(List<TableauDeBord.MarqueurCarte> mapMarkers, List<TableauDeBord.LigneTableau> tableRows) {

    public static DashboardResponse from(TableauDeBord t) {
        return new DashboardResponse(t.mapMarkers(), t.tableRows());
    }
}
