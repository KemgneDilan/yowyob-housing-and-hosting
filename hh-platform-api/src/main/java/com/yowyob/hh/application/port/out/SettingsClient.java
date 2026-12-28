package com.yowyob.hh.application.port.out;

import reactor.core.publisher.Mono;

/** settings-core (RT-Comops) : paramètres de la plateforme et séquences de numéros. */
public interface SettingsClient {
    /** Valeur d'un paramètre global, vide s'il n'est pas défini. */
    Mono<String> getParametre(String cle);

    /** Prochain numéro de document pour le préfixe (ex. RES, ANN). */
    Mono<String> genererNumero(String prefixe);
}
