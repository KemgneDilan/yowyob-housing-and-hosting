package com.yowyob.hh.application.service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import com.yowyob.hh.domain.event.EvenementDomaine;
import com.yowyob.hh.domain.event.TypeEvenement;
import com.yowyob.hh.domain.model.Annonce;
import com.yowyob.hh.domain.model.Hebergement;
import com.yowyob.hh.domain.model.Reservation;

/** Construction des événements : toujours les identifiants utiles aux consommateurs (destinataires). */
final class Evenements {

    private Evenements() {
    }

    static EvenementDomaine reservation(TypeEvenement type, Reservation r, UUID proprietaireBaId, String motif) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("reservationId", r.id().toString());
        d.put("reference", r.reference());
        d.put("hebergementId", r.hebergementId().toString());
        d.put("annonceId", r.annonceId() == null ? null : r.annonceId().toString());
        d.put("inviteActorId", r.inviteActorId().toString());
        d.put("proprietaireBaId", proprietaireBaId == null ? null : proprietaireBaId.toString());
        d.put("arrivee", r.periode().arrivee().toString());
        d.put("depart", r.periode().depart().toString());
        d.put("participation", r.participation().toPlainString());
        d.put("nature", r.nature());
        if (motif != null) {
            d.put("motif", motif);
        }
        return EvenementDomaine.de(type, r.id(), r.hebergementId(), d);
    }

    static EvenementDomaine annonce(TypeEvenement type, Annonce a, String motif) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("annonceId", a.id().toString());
        d.put("titre", a.titre());
        d.put("proprietaireBaId", a.proprietaireBaId().toString());
        d.put("statut", a.statut().name());
        if (motif != null) {
            d.put("motif", motif);
        }
        return EvenementDomaine.de(type, a.id(), a.id(), d);
    }

    static EvenementDomaine hebergement(TypeEvenement type, Hebergement h, Map<String, Object> extra) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("hebergementId", h.id().toString());
        d.put("proprietaireBaId", h.proprietaireBaId().toString());
        d.put("type", h.type().name());
        d.put("statut", h.statut().name());
        if (extra != null) {
            d.putAll(extra);
        }
        return EvenementDomaine.de(type, h.id(), h.id(), d);
    }
}
