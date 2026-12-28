package com.yowyob.hh.adapter.out.persistence;

import io.r2dbc.postgresql.codec.Json;
import java.util.List;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import com.yowyob.hh.domain.model.Equipement;

/** Conversion des colonnes JSONB (listes) entre la base et le domaine. */
@Component
public class JsonColonnes {

    private static final TypeReference<List<String>> TEXTES = new TypeReference<>() { };
    private static final TypeReference<List<Equipement>> EQUIPEMENTS = new TypeReference<>() { };

    private final JsonMapper mapper;

    public JsonColonnes(JsonMapper mapper) {
        this.mapper = mapper;
    }

    public Json ecrire(List<?> valeurs) {
        return Json.of(mapper.writeValueAsString(valeurs == null ? List.of() : valeurs));
    }

    public List<String> textes(Json json) {
        return json == null ? List.of() : mapper.readValue(json.asString(), TEXTES);
    }

    public List<Equipement> equipements(Json json) {
        return json == null ? List.of() : mapper.readValue(json.asString(), EQUIPEMENTS);
    }
}
