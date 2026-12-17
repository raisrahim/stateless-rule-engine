package com.raisrahim.statelessruleengine.service.operator;

import tools.jackson.databind.JsonNode;
import com.raisrahim.statelessruleengine.model.DataType;
import java.util.function.Consumer;

abstract class AbstractScalarOperatorStrategy implements OperatorStrategy {
    @Override
    public void validateValue(String field, DataType dataType, JsonNode value, Consumer<JsonNode> validateScalar) {
        validateScalar.accept(value);
    }
}
