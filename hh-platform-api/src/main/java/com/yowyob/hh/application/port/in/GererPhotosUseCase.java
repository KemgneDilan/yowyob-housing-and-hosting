package com.yowyob.hh.application.port.in;

import java.util.List;
import java.util.UUID;
import reactor.core.publisher.Mono;
import com.yowyob.hh.domain.model.Annonce;

/** UC21 — Ajouter (purge EXIF + file-core), supprimer, réordonner les photos d'une annonce. */
public interface GererPhotosUseCase {
    Mono<Annonce> ajouter(UUID annonceId, List<PhotoBrute> photos, Acteur acteur);

    Mono<Annonce> supprimer(UUID annonceId, String photoRef, Acteur acteur);

    Mono<Annonce> reordonner(UUID annonceId, List<String> ordre, Acteur acteur);
}
