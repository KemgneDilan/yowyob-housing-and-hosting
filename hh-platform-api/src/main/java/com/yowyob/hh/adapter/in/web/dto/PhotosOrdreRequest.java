package com.yowyob.hh.adapter.in.web.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;

/** UC21 — nouvel ordre des photos (identifiants file-core). */
public record PhotosOrdreRequest(@NotEmpty List<String> ordre) {
}
