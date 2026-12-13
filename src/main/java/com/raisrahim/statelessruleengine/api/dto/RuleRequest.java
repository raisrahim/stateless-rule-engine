package com.raisrahim.statelessruleengine.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.raisrahim.statelessruleengine.model.MissingValuePolicy;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.JsonNode;

public record RuleRequest(
        @NotBlank(message = "Rule name is required and must not be blank") String name,
        MissingValuePolicy missingValuePolicy,
        @NotNull(message = "Rule expression is required") JsonNode expression) {

    @AssertTrue(message = "Rule expression must be an object")
    @JsonIgnore
    public boolean isExpressionObject() {
        return expression == null || expression.isObject();
    }
}
