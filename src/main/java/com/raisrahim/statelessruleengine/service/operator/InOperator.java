package com.raisrahim.statelessruleengine.service.operator;

import tools.jackson.databind.JsonNode;
import com.raisrahim.statelessruleengine.exception.RuleValidationException;
import com.raisrahim.statelessruleengine.model.ComparisonOperator;
import com.raisrahim.statelessruleengine.model.DataType;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;

@Component
public class InOperator implements OperatorStrategy {
    @Override
    public ComparisonOperator operator() {
        return ComparisonOperator.IN;
    }

    @Override
    public boolean supports(DataType dataType) {
        return dataType != DataType.BOOLEAN;
    }

    @Override
    public void validateValue(String field, DataType dataType, JsonNode value, Consumer<JsonNode> validateScalar) {
        if (!value.isArray() || value.isEmpty()) {
            throw new RuleValidationException("Operator IN requires a non-empty array for field '" + field + "'");
        }
        for (JsonNode item : value) {
            if (item.isObject()) {
                throw new RuleValidationException(
                        "Relative-time values are not allowed inside IN for field '" + field + "'");
            }
            validateScalar.accept(item);
        }
    }

    @Override
    public List<JsonNode> expectedValues(JsonNode value) {
        List<JsonNode> expectedValues = new ArrayList<>();
        value.forEach(expectedValues::add);
        return expectedValues;
    }

    @Override
    public boolean evaluate(Object actual, List<Object> expectedValues) {
        return expectedValues.contains(actual);
    }
}
