package com.yowyob.hh.application.port.out;

import reactor.core.publisher.Mono;

/** file-core (RT-Comops) : stockage des photos d'annonce, déjà purgées de leurs métadonnées. */
public interface FileClient {
    /** Renvoie l'identifiant file-core du fichier. */
    Mono<String> uploadFichier(Fichier fichier);

    /** URL signée de lecture. */
    Mono<String> downloadFichier(String reference);

    /** Rattache un fichier à une cible métier (document-hub). */
    Mono<Void> rattacher(String reference, String cibleType, String cibleId);

    record Fichier(String nom, String contentType, byte[] contenu, boolean publique) {
    }
}
