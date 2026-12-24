package com.medikart.common.web;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * One page of a list (report §10.1): {@code { items, page, size, hasNext }}. {@code page} starts at
 * 0; there is no total count, only whether another page exists.
 */
public record PageResponse<T>(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<T> items,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int page,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int size,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean hasNext) {

    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 50;

    /**
     * Builds the page from the elements read from position {@code page * size}: ask the database
     * for {@code size + 1}, the extra one only tells that there is a next page.
     */
    public static <T> PageResponse<T> of(List<T> fetched, int page, int size) {
        boolean hasNext = fetched.size() > size;
        return new PageResponse<>(List.copyOf(hasNext ? fetched.subList(0, size) : fetched), page, size, hasNext);
    }
}
