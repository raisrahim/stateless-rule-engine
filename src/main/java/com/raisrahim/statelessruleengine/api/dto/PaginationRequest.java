package com.raisrahim.statelessruleengine.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PaginationRequest {
    @Min(value = 0, message = "page must be zero or greater")
    @Schema(description = "Zero-based page index", defaultValue = "0")
    private int page = 0;

    @Min(value = 1, message = "size must be at least one")
    @Max(value = MAX_SIZE, message = "size must not exceed " + MAX_SIZE)
    @Schema(description = "Number of rules per page", defaultValue = "10", minimum = "1", maximum = "" + MAX_SIZE)
    private int size = 10;
    private static final int MAX_SIZE = 100;
}
