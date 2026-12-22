package com.medikart.seed;

/**
 * What a seed run did.
 *
 * @param created documents inserted by this run
 * @param skipped documents left untouched because they already exist
 */
public record SeedReport(int created, int skipped) {}
