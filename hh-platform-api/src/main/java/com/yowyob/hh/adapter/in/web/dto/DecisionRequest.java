package com.yowyob.hh.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** UC16 (litige) et UC15 (rejet, suspension) : décision motivée. */
public record DecisionRequest(@NotBlank @Size(max = 1000) String motif) {
}
