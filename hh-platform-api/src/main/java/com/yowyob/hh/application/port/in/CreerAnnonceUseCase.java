package com.yowyob.hh.application.port.in;

import java.util.List;
import java.util.UUID;
import reactor.core.publisher.Mono;
import com.yowyob.hh.domain.model.Annonce;
import com.yowyob.hh.domain.model.Hebergement;

/** UC10 — Assistant : crée l'hébergement et l'annonce ensemble (BROUILLON), puis soumission. */
public interface CreerAnnonceUseCase {
    Mono<AnnonceCreee> creer(CreationAnnonce commande, List<PhotoBrute> photos, Acteur acteur);

    Mono<Annonce> soumettre(UUID annonceId, Acteur acteur);

    record AnnonceCreee(Annonce annonce, Hebergement hebergement) {
    }
}
