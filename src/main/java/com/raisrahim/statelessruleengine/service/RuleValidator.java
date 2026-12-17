package com.raisrahim.statelessruleengine.service;

import tools.jackson.databind.JsonNode;
import com.raisrahim.statelessruleengine.model.MissingValuePolicy;
import com.raisrahim.statelessruleengine.model.RuleNode;

public interface RuleValidator {
    MissingValuePolicy validatePolicy(MissingValuePolicy policy);

    void validateDefinition(String name, JsonNode expression);

    RuleNode parseStoredExpression(JsonNode expression);
}
