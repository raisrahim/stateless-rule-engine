package com.raisrahim.statelessruleengine.service.operator;

import tools.jackson.databind.JsonNode;
import com.raisrahim.statelessruleengine.model.ComparisonOperator;
import com.raisrahim.statelessruleengine.model.DataType;
import java.util.List;
import java.util.function.Consumer;

public interface OperatorStrategy {
    ComparisonOperator operator();

    boolean supports(DataType dataType);

    void validateValue(String field, DataType dataType, JsonNode value, Consumer<JsonNode> validateScalar);

    default List<JsonNode> expectedValues(JsonNode value) {
        return List.of(value);
    }

    boolean evaluate(Object actual, List<Object> expectedValues);
}
