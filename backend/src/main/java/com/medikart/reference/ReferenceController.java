package com.medikart.reference;

import com.medikart.common.ApiPaths;
import com.medikart.common.i18n.ApiLanguage;
import io.swagger.v3.oas.annotations.Operation;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Reference data (report §10.2): the active specialties and symptoms, in display order, translated
 * to the language of {@code Accept-Language} (French by default). Short lists: no pagination. Who
 * may call them is decided in {@code security.SecurityConfig}.
 */
@RestController
@RequestMapping(ApiPaths.BASE)
class ReferenceController {

    private final SpecialtyRepository specialties;
    private final SymptomRepository symptoms;

    ReferenceController(SpecialtyRepository specialties, SymptomRepository symptoms) {
        this.specialties = specialties;
        this.symptoms = symptoms;
    }

    @GetMapping("/specialties")
    @Operation(summary = "The specialties", description = "Active specialties in display order, translated.")
    List<SpecialtyResponse> specialties(
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        ApiLanguage language = ApiLanguage.from(acceptLanguage);
        return specialties.findByIsActiveTrueOrderBySortOrderAscCodeAsc().stream()
                .map(specialty -> SpecialtyResponse.of(specialty, language))
                .toList();
    }

    @GetMapping("/symptoms")
    @Operation(summary = "The symptoms", description = "Active symptoms in chip order, translated.")
    List<SymptomResponse> symptoms(
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        ApiLanguage language = ApiLanguage.from(acceptLanguage);
        return symptoms.findByIsActiveTrueOrderBySortOrderAscCodeAsc().stream()
                .map(symptom -> SymptomResponse.of(symptom, language))
                .toList();
    }
}
