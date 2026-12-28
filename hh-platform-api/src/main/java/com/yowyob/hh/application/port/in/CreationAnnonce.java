package com.yowyob.hh.application.port.in;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import com.yowyob.hh.domain.enums.TypeHebergement;
import com.yowyob.hh.domain.model.Equipement;

public record CreationAnnonce(String titre, String description, List<String> reglesDeVie, HebergementPart hebergement) {

    /** Partie « hébergement » de l'assistant UC10. */
    public record HebergementPart(TypeHebergement type, int capaciteMax, UUID adresseId, String ville, String quartier,
            String pointRepere, Double latitude, Double longitude, List<Equipement> equipements, BigDecimal chargesEau,
            BigDecimal chargesElectricite, BigDecimal chargesInternet, BigDecimal chargesMenage,
            Integer nuitsOuvrables) {
    }
}
