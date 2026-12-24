package com.medikart.doctor;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * An amount of money (ERD object {@code Money}: {@code {amount ≥ 0, currency: USD|CDF}}).
 *
 * @param amount whole units, zero or more (the report shows "20 USD" and "45 000 CDF", CDF without decimals)
 * @param currency USD or CDF
 */
public record Money(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int amount,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Currency currency) {

    public Money {
        if (amount < 0) {
            throw new IllegalArgumentException("An amount cannot be negative");
        }
        if (currency == null) {
            throw new IllegalArgumentException("A currency is required");
        }
    }
}
