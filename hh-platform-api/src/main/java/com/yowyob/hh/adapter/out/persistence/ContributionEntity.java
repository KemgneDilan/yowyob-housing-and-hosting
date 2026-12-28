package com.yowyob.hh.adapter.out.persistence;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("regle_contribution")
public record ContributionEntity(@Id UUID id, UUID annonceId, String type, BigDecimal montantParNuit,
        LocalDate debut, LocalDate fin, Integer priorite) {
}
