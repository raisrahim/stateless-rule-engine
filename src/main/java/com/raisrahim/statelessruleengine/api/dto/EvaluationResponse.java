package com.raisrahim.statelessruleengine.api.dto;

import java.time.Instant;

public record EvaluationResponse(
        String evaluationId,
        String ruleCode,
        boolean result,
        Instant evaluatedAt) {}
