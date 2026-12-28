package com.yowyob.hh.application.port.in;

import java.util.UUID;
import reactor.core.publisher.Flux;
import com.yowyob.hh.domain.enums.StatutAnnonce;
import com.yowyob.hh.domain.model.Annonce;

/** UC9 — Annonces de l'hôte, avec le type de l'hébergement lié. */
public interface MesAnnoncesUseCase {
    Flux<AnnonceResume> mesAnnonces(Acteur acteur, StatutAnnonce statut);

    record AnnonceResume(Annonce annonce, UUID hebergementId, String typeHebergement) {
    }
}
