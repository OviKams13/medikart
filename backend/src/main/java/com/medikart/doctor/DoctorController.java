package com.medikart.doctor;

import com.medikart.common.ApiPaths;
import com.medikart.common.error.ApiError;
import com.medikart.common.i18n.ApiLanguage;
import com.medikart.common.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Doctors for patients (report §10.2 "Doctors", plan 6.8): role PATIENT, listed doctors only,
 * pages of 20 (50 at most). Specialty labels follow {@code Accept-Language}.
 */
@RestController
@RequestMapping(ApiPaths.BASE + "/doctors")
class DoctorController {

    private static final int MAX_PAGE = 10_000;

    private final DoctorCatalogService service;

    DoctorController(DoctorCatalogService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(
            summary = "List the doctors",
            description = "Top order: rated doctors first by rating, then by years of experience. Optional filters:"
                    + " symptom (its related specialties) and specialty.")
    @ApiResponse(responseCode = "200", description = "One page of doctors")
    @ApiResponse(
            responseCode = "422",
            description = "Invalid page, size or sort (VALIDATION_ERROR)",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    PageResponse<DoctorSummaryResponse> list(
            @RequestParam(required = false) String symptom,
            @RequestParam(required = false) String specialty,
            @RequestParam(defaultValue = "top") @Pattern(regexp = "top", message = "The only sort is top") String sort,
            @RequestParam(defaultValue = "0") @Min(0) @Max(MAX_PAGE) int page,
            @RequestParam(defaultValue = "" + PageResponse.DEFAULT_SIZE) @Min(1) @Max(PageResponse.MAX_SIZE) int size,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return service.list(symptom, specialty, page, size, ApiLanguage.from(acceptLanguage));
    }

    @GetMapping("/search")
    @Operation(
            summary = "Search the doctors",
            description = "At least 2 characters. Name prefix matches first, then whole words of names, specialties"
                    + " and symptoms (French or English). Accents and case are ignored.")
    @ApiResponse(responseCode = "200", description = "One page of doctors")
    @ApiResponse(
            responseCode = "422",
            description = "Fewer than 2 characters (QUERY_TOO_SHORT) or invalid parameter (VALIDATION_ERROR)",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    PageResponse<DoctorSummaryResponse> search(
            @RequestParam("q") @Size(max = 100) String query,
            @RequestParam(defaultValue = "0") @Min(0) @Max(MAX_PAGE) int page,
            @RequestParam(defaultValue = "" + PageResponse.DEFAULT_SIZE) @Min(1) @Max(PageResponse.MAX_SIZE) int size,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return service.search(query, page, size, ApiLanguage.from(acceptLanguage));
    }

    @GetMapping("/{id}")
    @Operation(summary = "A doctor's profile")
    @ApiResponse(responseCode = "200", description = "The profile")
    @ApiResponse(
            responseCode = "404",
            description = "Unknown or unlisted doctor (NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    DoctorProfileResponse profile(
            @PathVariable String id,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return service.profile(id, ApiLanguage.from(acceptLanguage));
    }
}
