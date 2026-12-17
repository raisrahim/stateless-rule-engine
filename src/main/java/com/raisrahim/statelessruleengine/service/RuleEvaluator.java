package com.raisrahim.statelessruleengine.service;

import tools.jackson.databind.JsonNode;
import com.raisrahim.statelessruleengine.model.MissingValuePolicy;
import com.raisrahim.statelessruleengine.model.RuleNode;
import java.time.Instant;
import java.time.ZoneOffset;

public interface RuleEvaluator {
    boolean evaluate(
            RuleNode root,
            JsonNode facts,
            MissingValuePolicy missingValuePolicy,
            Instant evaluatedAt,
            ZoneOffset evaluationOffset);
}
