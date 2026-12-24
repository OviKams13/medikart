package com.medikart.doctor;

import com.medikart.clinic.Address;
import com.medikart.clinic.Clinic;
import io.swagger.v3.oas.annotations.media.Schema;

/** The establishment shown on a doctor's profile (decision D1.1-19). */
public record ClinicResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
        @Schema(nullable = true) String addressLine,
        @Schema(nullable = true) String city,
        @Schema(nullable = true) String country,
        @Schema(nullable = true) String phone) {

    static ClinicResponse of(Clinic clinic) {
        Address address = clinic.address();
        return new ClinicResponse(
                clinic.id(),
                clinic.name(),
                address == null ? null : address.line(),
                address == null ? null : address.city(),
                address == null ? null : address.country(),
                clinic.phone());
    }
}
