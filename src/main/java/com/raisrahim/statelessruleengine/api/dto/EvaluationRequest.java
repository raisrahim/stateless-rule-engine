package com.raisrahim.statelessruleengine.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.JsonNode;

public record EvaluationRequest(
        @NotBlank(message = "'ruleCode' is required") String ruleCode,
        @NotNull(message = "'facts' is required") JsonNode facts,
        String evaluatedAt) {

    @AssertTrue(message = "'facts' must be an object")
    @JsonIgnore
    public boolean isFactsObject() {
        return facts == null || facts.isObject();
    }
}
