package com.yowyob.hh.adapter.out.kernel;

import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Lecture des réponses du Kernel : enveloppe {success, data, message, errorCode}, ou corps brut. */
@Component
public class KernelReponse {

    private final JsonMapper mapper;

    public KernelReponse(JsonMapper mapper) {
        this.mapper = mapper;
    }

    public JsonNode data(String corps) {
        if (corps == null || corps.isBlank()) {
            return mapper.missingNode();
        }
        JsonNode racine = mapper.readTree(corps);
        return racine.has("data") && racine.has("success") ? racine.get("data") : racine;
    }

    public String texte(JsonNode noeud, String... champs) {
        for (String champ : champs) {
            JsonNode v = noeud.path(champ);
            if (!v.isMissingNode() && !v.isNull() && !v.asString().isBlank()) {
                return v.asString();
            }
        }
        return null;
    }

    public String json(JsonNode noeud) {
        return mapper.writeValueAsString(noeud);
    }
}
