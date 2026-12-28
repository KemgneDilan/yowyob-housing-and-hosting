package com.yowyob.hh.adapter.out.messaging;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import com.yowyob.hh.domain.event.EvenementDomaine;
import com.yowyob.hh.domain.event.TypeEvenement;

/** Format JSON des événements sur Kafka (identique pour l'émetteur et les consommateurs). */
@Component
public class EvenementCodec {

    private static final TypeReference<Map<String, Object>> CARTE = new TypeReference<>() { };

    private final JsonMapper mapper;

    public EvenementCodec(JsonMapper mapper) {
        this.mapper = mapper;
    }

    public String ecrire(EvenementDomaine e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("eventId", e.eventId().toString());
        m.put("type", e.type().name());
        m.put("agregatId", e.agregatId() == null ? null : e.agregatId().toString());
        m.put("cle", e.cle());
        m.put("occurredAt", e.occurredAt().toString());
        m.put("donnees", e.donnees());
        return mapper.writeValueAsString(m);
    }

    @SuppressWarnings("unchecked")
    public EvenementDomaine lire(String json) {
        Map<String, Object> m = mapper.readValue(json, CARTE);
        Object agregat = m.get("agregatId");
        return new EvenementDomaine(UUID.fromString((String) m.get("eventId")),
                TypeEvenement.valueOf((String) m.get("type")),
                agregat == null ? null : UUID.fromString(agregat.toString()),
                (String) m.get("cle"), (Map<String, Object>) m.get("donnees"),
                Instant.parse((String) m.get("occurredAt")));
    }
}
