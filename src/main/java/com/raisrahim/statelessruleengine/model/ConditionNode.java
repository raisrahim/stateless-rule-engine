package com.raisrahim.statelessruleengine.model;

import tools.jackson.databind.JsonNode;

public record ConditionNode(String field, DataType dataType, ComparisonOperator operator, JsonNode value)
        implements RuleNode {}
