package com.medikart.doctor;

import com.medikart.common.ApiPaths;
import com.medikart.common.error.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The booking calendar of a doctor (report §10.2, plan 7.8): role PATIENT, listed doctors only. */
@RestController
@RequestMapping(ApiPaths.BASE + "/doctors/{id}/available-days")
class AvailableDaysController {

    private final AvailabilityService service;

    AvailableDaysController(AvailabilityService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(
            summary = "Days with a free slot",
            description = "Civil days in the doctor's timezone with at least one free slot, between 30 minutes"
                    + " and 14 days from now (server clock).")
    @ApiResponse(responseCode = "200", description = "The days")
    @ApiResponse(
            responseCode = "404",
            description = "Unknown or unlisted doctor (NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    AvailableDaysResponse availableDays(@PathVariable String id) {
        return service.availableDays(id);
    }
}
