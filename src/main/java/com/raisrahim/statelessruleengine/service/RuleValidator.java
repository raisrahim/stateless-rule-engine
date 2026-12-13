package com.raisrahim.statelessruleengine.service;

import tools.jackson.databind.JsonNode;
import com.raisrahim.statelessruleengine.api.ApiException;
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
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class RuleValidator {
    public MissingValuePolicy validatePolicy(MissingValuePolicy policy) {
    if (policy == null) {
        log.debug("Missing value policy omitted; defaulting to FAIL_CLOSED");
        return MissingValuePolicy.FAIL_CLOSED;
    }
    return policy;
    }

    public void validateDefinition(String name, JsonNode expression) {
        if (name == null || name.isBlank()) {
            throw validation("Rule name is required and must not be blank");
        }
        if (expression == null || !expression.isObject()) {
            throw validation("Rule expression must be an object");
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
            throw validation("Every expression node must be an object");
        }
        JsonNode logicalNode = node.get("logicalOperator");
        if (logicalNode != null) {
            if (!logicalNode.isTextual()) {
                throw validation("logicalOperator must be AND or OR");
            }
            LogicalOperator logicalOperator;
            try {
                logicalOperator = LogicalOperator.valueOf(logicalNode.asText());
            } catch (IllegalArgumentException exception) {
                throw validation("logicalOperator must be AND or OR");
            }
            JsonNode children = node.get("conditions");
            if (children == null || !children.isArray() || children.isEmpty()) {
                throw validation("Logical groups must contain at least one condition");
            }
            List<RuleNode> parsedChildren = new ArrayList<>();
            for (JsonNode child : children) {
                parsedChildren.add(parseNode(child, fieldTypes));
            }
            return new GroupNode(logicalOperator, List.copyOf(parsedChildren));
        }

        JsonNode fieldNode = node.get("field");
        if (fieldNode == null || !fieldNode.isTextual() || fieldNode.asText().isBlank()) {
            throw validation("Condition field is required and must not be blank");
        }
        String field = fieldNode.asText();
        DataType dataType = enumValue(node.get("dataType"), DataType.class, "dataType");
        ComparisonOperator operator =
                enumValue(node.get("operator"), ComparisonOperator.class, "operator");
        if (!isCompatible(dataType, operator)) {
            throw validation("Operator " + operator + " is not supported for field '" + field + "' of type " + dataType);
        }
        DataType previousType = fieldTypes.putIfAbsent(field, dataType);
        if (previousType != null && previousType != dataType) {
            throw validation("Field '" + field + "' must use the same dataType throughout the rule");
        }

        JsonNode value = node.get("value");
        if (value == null) {
            throw validation("Condition value is required for field '" + field + "'");
        }
        validateValue(field, dataType, operator, value);
        return new ConditionNode(field, dataType, operator, value.deepCopy());
    }

    private void validateValue(String field, DataType type, ComparisonOperator operator, JsonNode value) {
        if (operator == ComparisonOperator.IN || operator == ComparisonOperator.BETWEEN) {
            if (!value.isArray() || value.isEmpty()) {
                throw validation("Operator " + operator + " requires a non-empty array for field '" + field + "'");
            }
            if (operator == ComparisonOperator.BETWEEN && value.size() != 2) {
                throw validation("BETWEEN requires exactly two values for field '" + field + "'");
            }
            for (JsonNode item : value) {
                if (operator == ComparisonOperator.IN && item.isObject()) {
                    throw validation("Relative-time values are not allowed inside IN for field '" + field + "'");
                }
                validateScalar(field, type, item);
            }
            return;
        }
        validateScalar(field, type, value);
    }

    private void validateScalar(String field, DataType type, JsonNode value) {
        if (value.isObject()) {
            if (type != DataType.DATE && type != DataType.DATETIME) {
                throw validation("Relative-time values are only supported for DATE and DATETIME fields");
            }
            validateRelativeValue(field, value);
            return;
        }

        boolean valid = switch (type) {
            case STRING -> value.isTextual();
            case NUMBER -> value.isNumber();
            case BOOLEAN -> value.isBoolean();
            case DATE -> isDate(value);
            case DATETIME -> isDateTime(value);
        };
        if (!valid) {
            if (type == DataType.DATETIME) {
                throw new ApiException(
                        "INVALID_DATETIME_FORMAT",
                        "Field '" + field
                                + "' expects a timezone-aware ISO 8601 datetime (e.g. '2026-12-20T00:00:00Z')",
                        HttpStatus.UNPROCESSABLE_ENTITY);
            }
            throw validation("Value for field '" + field + "' must match dataType " + type);
        }
    }

    private void validateRelativeValue(String field, JsonNode value) {
        JsonNode relativeTo = value.get("relativeTo");
        if (relativeTo == null
                || !relativeTo.isTextual()
                || !(relativeTo.asText().equals("NOW") || relativeTo.asText().equals("TODAY"))) {
            throw validation("Field '" + field + "' relativeTo must be NOW or TODAY");
        }
        JsonNode offset = value.get("offset");
        if (offset != null && !offset.isNull()) {
            if (!offset.isTextual()) {
                throw validation("Field '" + field + "' offset must be an ISO 8601 duration");
            }
            try {
                parseOffset(offset.asText());
            } catch (DateTimeException | ArithmeticException exception) {
                throw validation("Field '" + field + "' offset must be an ISO 8601 duration");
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
        if (!value.isTextual()) {
            return false;
        }
        try {
            LocalDate.parse(value.asText());
            return true;
        } catch (DateTimeException exception) {
            return false;
        }
    }

    private boolean isDateTime(JsonNode value) {
        if (!value.isTextual()) {
            return false;
        }
        try {
            OffsetDateTime.parse(value.asText());
            return true;
        } catch (DateTimeException exception) {
            return false;
        }
    }

    private <T extends Enum<T>> T enumValue(JsonNode value, Class<T> enumType, String property) {
        if (value == null || !value.isTextual()) {
            throw validation("Condition " + property + " is required and must be valid");
        }
        try {
            return Enum.valueOf(enumType, value.asText());
        } catch (IllegalArgumentException exception) {
            throw validation("Condition " + property + " is not supported");
        }
    }

    private ApiException validation(String message) {
        log.debug("Rule validation failed: {}", message);
        return new ApiException("RULE_VALIDATION_FAILED", message, HttpStatus.UNPROCESSABLE_ENTITY);
    }

    record DateOffset(Period period, Duration duration) {}
}
