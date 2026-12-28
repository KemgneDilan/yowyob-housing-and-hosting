package com.yowyob.hh.adapter.in.web.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import com.yowyob.hh.domain.enums.TypeBlocage;

/** UC14a — période [debut, fin) retirée à la réservation (fin exclue, comme un départ). */
public record BlocageRequest(@NotNull LocalDate debut, @NotNull LocalDate fin, TypeBlocage type) {
}
