package com.yowyob.hh.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import com.yowyob.hh.domain.enums.TypeContribution;
import com.yowyob.hh.domain.exception.BusinessRuleException;

/**
 * Règle de contribution d'une annonce (UC13). En V0 elles sont enregistrées et exposées, mais la
 * stratégie d'amortissement ne les applique pas encore (pack de prompts n° 5) : elles préparent les
 * stratégies suivantes sans changer le schéma.
 */
public record RegleContribution(UUID id, UUID annonceId, TypeContribution type, BigDecimal montantParNuit,
        LocalDate debut, LocalDate fin, int priorite) {

    public RegleContribution {
        if (type == null) {
            throw new BusinessRuleException("Le type de règle est obligatoire.");
        }
        if (montantParNuit == null || montantParNuit.signum() < 0) {
            throw new BusinessRuleException("Le montant par nuit doit être positif ou nul.");
        }
        if (debut != null && fin != null && debut.isAfter(fin)) {
            throw new BusinessRuleException("Le début d'une règle doit précéder sa fin.");
        }
        if (type == TypeContribution.SAISON && (debut == null || fin == null)) {
            throw new BusinessRuleException("Une règle de saison doit avoir un début et une fin.");
        }
    }

    /** La règle s'applique-t-elle à la nuit du {@code jour} ? (bornes ouvertes = sans limite) */
    public boolean couvre(LocalDate jour) {
        return (debut == null || !jour.isBefore(debut)) && (fin == null || !jour.isAfter(fin));
    }
}
