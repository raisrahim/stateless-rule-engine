package com.raisrahim.statelessruleengine.service.operator;

import tools.jackson.databind.JsonNode;
import com.raisrahim.statelessruleengine.exception.RuleValidationException;
import com.raisrahim.statelessruleengine.model.ComparisonOperator;
import com.raisrahim.statelessruleengine.model.DataType;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;

@Component
public class BetweenOperator implements OperatorStrategy {
    @Override
    public ComparisonOperator operator() {
        return ComparisonOperator.BETWEEN;
    }

    @Override
    public boolean supports(DataType dataType) {
        return dataType == DataType.NUMBER || dataType == DataType.DATE || dataType == DataType.DATETIME;
    }

    @Override
    public List<JsonNode> expectedValues(JsonNode value) {
        return List.of(value.get(0), value.get(1));
    }

    @Override
    public void validateValue(String field, DataType dataType, JsonNode value, Consumer<JsonNode> validateScalar) {
        if (!value.isArray() || value.isEmpty()) {
            throw new RuleValidationException(
                    "Operator BETWEEN requires a non-empty array for field '" + field + "'");
        }
        if (value.size() != 2) {
            throw new RuleValidationException("BETWEEN requires exactly two values for field '" + field + "'");
        }
        JsonNode lower = value.get(0);
        JsonNode upper = value.get(1);
        validateScalar.accept(lower);
        validateScalar.accept(upper);
        if (!lower.isObject() && !upper.isObject() && !isLessThan(dataType, lower, upper)) {
            throw new RuleValidationException(
                    "BETWEEN requires the first value to be less than the second for field '" + field + "'");
        }
    }

    @Override
    public boolean evaluate(Object actual, List<Object> expectedValues) {
        return OperatorValues.compare(actual, expectedValues.get(0)) >= 0
                && OperatorValues.compare(actual, expectedValues.get(1)) <= 0;
    }

    private boolean isLessThan(DataType type, JsonNode first, JsonNode second) {
        return switch (type) {
            case NUMBER -> first.decimalValue().compareTo(second.decimalValue()) < 0;
            case DATE -> LocalDate.parse(first.asString()).isBefore(LocalDate.parse(second.asString()));
            case DATETIME -> OffsetDateTime.parse(first.asString()).isBefore(OffsetDateTime.parse(second.asString()));
            default -> throw new IllegalStateException("BETWEEN is not supported for dataType " + type);
        };
    }
}
