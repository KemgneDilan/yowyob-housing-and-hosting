package com.yowyob.hh.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RefusRequest(@NotBlank @Size(max = 1000) String motif) {
}
