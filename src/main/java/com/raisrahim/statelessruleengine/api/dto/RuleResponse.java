package com.raisrahim.statelessruleengine.api.dto;

import com.raisrahim.statelessruleengine.model.MissingValuePolicy;
import java.time.Instant;
import tools.jackson.databind.JsonNode;

public record RuleResponse(
        String ruleCode,
        String name,
        MissingValuePolicy missingValuePolicy,
        JsonNode expression,
        Instant updatedAt) {}
