package com.yowyob.hh.application.port.in;

/** Photo reçue du client, pas encore purgée de ses métadonnées. */
public record PhotoBrute(String nom, String contentType, byte[] contenu) {
}
