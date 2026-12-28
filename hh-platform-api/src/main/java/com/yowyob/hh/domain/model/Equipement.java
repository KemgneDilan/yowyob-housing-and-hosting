package com.yowyob.hh.domain.model;

import com.yowyob.hh.domain.exception.BusinessRuleException;

public record Equipement(String nom, String categorie) {
    public Equipement {
        if (nom == null || nom.isBlank()) {
            throw new BusinessRuleException("Un équipement doit avoir un nom.");
        }
        nom = nom.trim();
        categorie = categorie == null || categorie.isBlank() ? "GENERAL" : categorie.trim();
    }
}
