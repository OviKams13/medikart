package com.medikart.doctor;

import com.medikart.common.ApiPaths;
import com.medikart.common.error.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.time.LocalDate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The slots of one day (report §10.2, plan 7.9): role PATIENT, listed doctors only. */
@RestController
@RequestMapping(ApiPaths.BASE + "/doctors/{id}/slots")
class SlotsController {

    private final AvailabilityService service;

    SlotsController(AvailabilityService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(
            summary = "Free slots of one day",
            description = "date is a civil day in the doctor's timezone (yyyy-MM-dd). Slots are instants in UTC."
                    + " A date outside the booking window has no slot.")
    @ApiResponse(responseCode = "200", description = "The free slots, possibly none")
    @ApiResponse(
            responseCode = "400",
            description = "Missing or unreadable date (MALFORMED_REQUEST)",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Unknown or unlisted doctor (NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    SlotsResponse slots(@PathVariable String id, @RequestParam LocalDate date) {
        return service.slots(id, date);
    }
}
