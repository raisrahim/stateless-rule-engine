package com.raisrahim.statelessruleengine.service;

import tools.jackson.databind.JsonNode;
import com.raisrahim.statelessruleengine.exception.InvalidDateTimeFormatException;
import com.raisrahim.statelessruleengine.exception.RuleValidationException;
import com.raisrahim.statelessruleengine.model.ComparisonOperator;
import com.raisrahim.statelessruleengine.model.ConditionNode;
import com.raisrahim.statelessruleengine.model.DataType;
import com.raisrahim.statelessruleengine.model.GroupNode;
import com.raisrahim.statelessruleengine.model.LogicalOperator;
import com.raisrahim.statelessruleengine.model.MissingValuePolicy;
import com.raisrahim.statelessruleengine.model.RuleNode;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.Period;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class RuleValidator {

    private static final String JSON_FIELD_LOGICAL_OPERATOR = "logicalOperator";
    private static final String JSON_FIELD_CONDITIONS = "conditions";
    private static final String JSON_FIELD_FIELD = "field";
    private static final String JSON_FIELD_DATA_TYPE = "dataType";
    private static final String JSON_FIELD_OPERATOR = "operator";
    private static final String JSON_FIELD_VALUE = "value";
    private static final String JSON_FIELD_RELATIVE_TO = "relativeTo";
    private static final String JSON_FIELD_OFFSET = "offset";

    public MissingValuePolicy validatePolicy(MissingValuePolicy policy) {
        if (policy == null) {
            log.debug("Missing value policy omitted; defaulting to FAIL_CLOSED");
            return MissingValuePolicy.FAIL_CLOSED;
        }
        return policy;
    }

    public void validateDefinition(String name, JsonNode expression) {
        if (name == null || name.isBlank()) {
            throw new RuleValidationException("Rule name is required and must not be blank");
        }
        if (expression == null || !expression.isObject()) {
            throw new RuleValidationException("Rule expression must be an object");
        }
        Map<String, DataType> fieldTypes = new HashMap<>();
        parseNode(expression, fieldTypes);
        log.debug("Validated rule definition with {} distinct field(s)", fieldTypes.size());
    }

    public RuleNode parseStoredExpression(JsonNode expression) {
        return parseNode(expression, new HashMap<>());
    }

    private RuleNode parseNode(JsonNode node, Map<String, DataType> fieldTypes) {
        if (!node.isObject()) {
            throw new RuleValidationException("Every expression node must be an object");
        }
        JsonNode logicalNode = node.get(JSON_FIELD_LOGICAL_OPERATOR);
        if (logicalNode != null) {
            if (!logicalNode.isString()) {
                throw new RuleValidationException(JSON_FIELD_LOGICAL_OPERATOR + " must be AND or OR");
            }
            LogicalOperator logicalOperator;
            try {
                logicalOperator = LogicalOperator.valueOf(logicalNode.asString());
            } catch (IllegalArgumentException exception) {
                throw new RuleValidationException(JSON_FIELD_LOGICAL_OPERATOR + " must be AND or OR");
            }
            JsonNode children = node.get(JSON_FIELD_CONDITIONS);
            if (children == null || !children.isArray() || children.isEmpty()) {
                throw new RuleValidationException("Logical groups must contain at least one condition");
            }
            List<RuleNode> parsedChildren = new ArrayList<>();
            for (JsonNode child : children) {
                parsedChildren.add(parseNode(child, fieldTypes));
            }
            return new GroupNode(logicalOperator, List.copyOf(parsedChildren));
        }

        JsonNode fieldNode = node.get(JSON_FIELD_FIELD);
        if (fieldNode == null || !fieldNode.isString() || fieldNode.asString().isBlank()) {
            throw new RuleValidationException("Condition field is required and must not be blank");
        }
        String field = fieldNode.asString();
        DataType dataType = enumValue(node.get(JSON_FIELD_DATA_TYPE), DataType.class, JSON_FIELD_DATA_TYPE);
        ComparisonOperator operator = enumValue(node.get(JSON_FIELD_OPERATOR), ComparisonOperator.class,
                JSON_FIELD_OPERATOR);
        if (!isCompatible(dataType, operator)) {
            throw new RuleValidationException(
                    "Operator " + operator + " is not supported for field '" + field + "' of type " + dataType);
        }
        DataType previousType = fieldTypes.putIfAbsent(field, dataType);
        if (previousType != null && previousType != dataType) {
            throw new RuleValidationException("Field '" + field + "' must use the same dataType throughout the rule");
        }

        JsonNode value = node.get(JSON_FIELD_VALUE);
        if (value == null) {
            throw new RuleValidationException("Condition value is required for field '" + field + "'");
        }
        validateValue(field, dataType, operator, value);
        return new ConditionNode(field, dataType, operator, value.deepCopy());
    }

    private void validateValue(String field, DataType type, ComparisonOperator operator, JsonNode value) {
        if (operator == ComparisonOperator.IN || operator == ComparisonOperator.BETWEEN) {
            if (!value.isArray() || value.isEmpty()) {
                throw new RuleValidationException(
                        "Operator " + operator + " requires a non-empty array for field '" + field + "'");
            }
            if (operator == ComparisonOperator.BETWEEN && value.size() != 2) {
                throw new RuleValidationException("BETWEEN requires exactly two values for field '" + field + "'");
            }
            for (JsonNode item : value) {
                if (operator == ComparisonOperator.IN && item.isObject()) {
                    throw new RuleValidationException(
                            "Relative-time values are not allowed inside IN for field '" + field + "'");
                }
                validateScalar(field, type, item);
            }
            if (operator == ComparisonOperator.BETWEEN
                    && !value.get(0).isObject()
                    && !value.get(1).isObject()
                    && !isLessThan(type, value.get(0), value.get(1))) {
                throw new RuleValidationException(
                        "BETWEEN requires the first value to be less than the second for field '" + field + "'");
            }
            return;
        }
        validateScalar(field, type, value);
    }

    private boolean isLessThan(DataType type, JsonNode first, JsonNode second) {
        return switch (type) {
            case NUMBER -> first.decimalValue().compareTo(second.decimalValue()) < 0;
            case DATE -> LocalDate.parse(first.asString()).isBefore(LocalDate.parse(second.asString()));
            case DATETIME -> OffsetDateTime.parse(first.asString()).isBefore(OffsetDateTime.parse(second.asString()));
            default -> throw new IllegalStateException("BETWEEN is not supported for dataType " + type);
        };
    }

    private void validateScalar(String field, DataType type, JsonNode value) {
        if (value.isObject()) {
            if (type != DataType.DATE && type != DataType.DATETIME) {
                throw new RuleValidationException(
                        "Relative-time values are only supported for DATE and DATETIME fields");
            }
            validateRelativeValue(field, value);
            return;
        }

        boolean valid = switch (type) {
            case STRING -> value.isString();
            case NUMBER -> value.isNumber();
            case BOOLEAN -> value.isBoolean();
            case DATE -> isDate(value);
            case DATETIME -> isDateTime(value);
        };
        if (!valid) {
            if (type == DataType.DATETIME) {
                throw new InvalidDateTimeFormatException(
                        "Field '" + field
                                + "' expects a timezone-aware ISO 8601 datetime (e.g. '2026-12-20T00:00:00Z')");
            }
            throw new RuleValidationException("Value for field '" + field + "' must match dataType " + type);
        }
    }

    private void validateRelativeValue(String field, JsonNode value) {
        JsonNode relativeTo = value.get(JSON_FIELD_RELATIVE_TO);
        if (relativeTo == null
                || !relativeTo.isString()
                || !(relativeTo.asString().equals("NOW") || relativeTo.asString().equals("TODAY"))) {
            throw new RuleValidationException(
                    "Field '" + field + "' " + JSON_FIELD_RELATIVE_TO + " must be NOW or TODAY");
        }
        JsonNode offset = value.get(JSON_FIELD_OFFSET);
        if (offset != null && !offset.isNull()) {
            if (!offset.isString()) {
                throw new RuleValidationException(
                        "Field '" + field + "' " + JSON_FIELD_OFFSET + " must be an ISO 8601 duration");
            }
            try {
                parseOffset(offset.asString());
            } catch (DateTimeException | ArithmeticException exception) {
                throw new RuleValidationException(
                        "Field '" + field + "' " + JSON_FIELD_OFFSET + " must be an ISO 8601 duration");
            }
        }
    }

    static DateOffset parseOffset(String value) {
        int timeSeparator = value.indexOf('T');
        if (timeSeparator < 0) {
            return new DateOffset(Period.parse(value), Duration.ZERO);
        }
        String datePart = value.substring(0, timeSeparator);
        String timePart = value.substring(timeSeparator);
        boolean negative = value.startsWith("-");
        Period period = datePart.equals("P") || datePart.equals("-P") || datePart.equals("+P")
                ? Period.ZERO
                : Period.parse(datePart);
        Duration duration = Duration.parse((negative ? "-" : "") + timePart);
        return new DateOffset(period, duration);
    }

    private boolean isCompatible(DataType type, ComparisonOperator operator) {
        return switch (operator) {
            case EQUALS, NOT_EQUALS -> true;
            case GREATER_THAN, GREATER_THAN_OR_EQUAL, LESS_THAN, LESS_THAN_OR_EQUAL, BETWEEN ->
                type == DataType.NUMBER || type == DataType.DATE || type == DataType.DATETIME;
            case STARTS_WITH, ENDS_WITH, CONTAINS -> type == DataType.STRING;
            case IN -> type != DataType.BOOLEAN;
        };
    }

    private boolean isDate(JsonNode value) {
        if (!value.isString()) {
            return false;
        }
        try {
            LocalDate.parse(value.asString());
            return true;
        } catch (DateTimeException exception) {
            return false;
        }
    }

    private boolean isDateTime(JsonNode value) {
        if (!value.isString()) {
            return false;
        }
        try {
            OffsetDateTime.parse(value.asString());
            return true;
        } catch (DateTimeException exception) {
            return false;
        }
    }

    private <T extends Enum<T>> T enumValue(JsonNode value, Class<T> enumType, String property) {
        if (value == null || !value.isString()) {
            throw new RuleValidationException("Condition " + property + " is required and must be valid");
        }
        try {
            return Enum.valueOf(enumType, value.asString());
        } catch (IllegalArgumentException exception) {
            throw new RuleValidationException("Condition " + property + " is not supported");
        }
    }

    record DateOffset(Period period, Duration duration) {
    }
}
