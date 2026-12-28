package com.yowyob.hh.application.port.in;

import java.util.List;
import java.util.UUID;
import reactor.core.publisher.Mono;
import com.yowyob.hh.domain.enums.TypeHebergement;
import com.yowyob.hh.domain.model.Annonce;
import com.yowyob.hh.domain.model.Equipement;

/** UC20 — Modifier une annonce ; un changement critique la renvoie en modération. */
public interface ModifierAnnonceUseCase {
    Mono<AnnonceModifiee> modifier(UUID annonceId, MiseAJourAnnonce miseAJour, Acteur acteur);

    /** Champs facultatifs : null = inchangé. */
    record MiseAJourAnnonce(String titre, String description, List<Equipement> equipements, List<String> reglesDeVie,
            TypeHebergement type) {
    }

    record AnnonceModifiee(Annonce annonce, boolean remiseEnModeration) {
    }
}
