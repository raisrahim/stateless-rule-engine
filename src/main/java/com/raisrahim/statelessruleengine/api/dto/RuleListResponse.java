package com.raisrahim.statelessruleengine.api.dto;

import com.raisrahim.statelessruleengine.model.MissingValuePolicy;
import java.time.Instant;
import java.util.List;

public record RuleListResponse(
        List<RuleSummary> rules,
        PageMetadata page) {

    public record RuleSummary(
            String ruleCode,
            String name,
            MissingValuePolicy missingValuePolicy,
            Instant updatedAt) {}

    public record PageMetadata(
            int number,
            int size,
            long totalElements,
            int totalPages) {}
}
