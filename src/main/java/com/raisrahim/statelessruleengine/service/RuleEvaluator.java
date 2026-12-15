package com.raisrahim.statelessruleengine.service;

import tools.jackson.databind.JsonNode;
import com.raisrahim.statelessruleengine.model.ComparisonOperator;
import com.raisrahim.statelessruleengine.model.ConditionNode;
import com.raisrahim.statelessruleengine.model.DataType;
import com.raisrahim.statelessruleengine.model.GroupNode;
import com.raisrahim.statelessruleengine.model.LogicalOperator;
import com.raisrahim.statelessruleengine.model.MissingValuePolicy;
import com.raisrahim.statelessruleengine.model.RuleNode;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.expression.Expression;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;

@Component
public class RuleEvaluator {
    private static final String ACTUAL = "actual";
    private static final String EXPECTED = "expected";
    private static final String VALUES = "values";
    private static final String LOWER = "lower";
    private static final String UPPER = "upper";

    private final SpelExpressionParser parser = new SpelExpressionParser();

    public boolean evaluate(
            RuleNode root,
            JsonNode facts,
            MissingValuePolicy missingValuePolicy,
            Instant evaluatedAt,
            ZoneOffset evaluationOffset) {
        Map<String, JsonNode> flattenedFacts = new HashMap<>();
        flatten("", facts, flattenedFacts);
        return evaluateNode(root, flattenedFacts, missingValuePolicy, evaluatedAt, evaluationOffset);
    }

    private boolean evaluateNode(
            RuleNode node,
            Map<String, JsonNode> facts,
            MissingValuePolicy policy,
            Instant evaluatedAt,
            ZoneOffset evaluationOffset) {
        if (node instanceof GroupNode group) {
            if (group.logicalOperator() == LogicalOperator.AND) {
                return group.conditions().stream()
                        .allMatch(child -> evaluateNode(child, facts, policy, evaluatedAt, evaluationOffset));
            }
            return group.conditions().stream()
                    .anyMatch(child -> evaluateNode(child, facts, policy, evaluatedAt, evaluationOffset));
        }
        return evaluateCondition(
                (ConditionNode) node, facts, policy, evaluatedAt, evaluationOffset);
    }

    private boolean evaluateCondition(
            ConditionNode condition,
            Map<String, JsonNode> facts,
            MissingValuePolicy policy,
            Instant evaluatedAt,
            ZoneOffset evaluationOffset) {
        JsonNode raw = facts.get(condition.field());
        if (raw == null || raw.isNull()) {
            return policy == MissingValuePolicy.FAIL_OPEN;
        }
        Object actual = convertFact(raw, condition.dataType());
        if (actual == InvalidValue.INSTANCE) {
            return false;
        }

        StandardEvaluationContext context = new StandardEvaluationContext();
        context.setVariable(ACTUAL, actual);
        bindExpected(context, condition, evaluatedAt, evaluationOffset);
        Expression expression = parser.parseExpression(spelExpression(condition.operator()));
        return Boolean.TRUE.equals(expression.getValue(context, Boolean.class));
    }

    private void bindExpected(
            StandardEvaluationContext context,
            ConditionNode condition,
            Instant evaluatedAt,
            ZoneOffset evaluationOffset) {
        JsonNode value = condition.value();
        if (condition.operator() == ComparisonOperator.IN) {
            List<Object> values = new ArrayList<>();
            value.forEach(
                    item -> values.add(convertExpected(item, condition.dataType(), evaluatedAt, evaluationOffset)));
            context.setVariable(VALUES, values);
        } else if (condition.operator() == ComparisonOperator.BETWEEN) {
            context.setVariable(
                    LOWER, convertExpected(value.get(0), condition.dataType(), evaluatedAt, evaluationOffset));
            context.setVariable(
                    UPPER, convertExpected(value.get(1), condition.dataType(), evaluatedAt, evaluationOffset));
        } else {
            context.setVariable(
                    EXPECTED,
                    convertExpected(value, condition.dataType(), evaluatedAt, evaluationOffset));
        }
    }

    private Object convertExpected(
            JsonNode value, DataType type, Instant evaluatedAt, ZoneOffset evaluationOffset) {
        if (value.isObject()) {
            return resolveRelative(value, type, evaluatedAt, evaluationOffset);
        }
        return convertScalar(value, type);
    }

    private Object convertFact(JsonNode value, DataType type) {
        try {
            return convertScalar(value, type);
        } catch (DateTimeException | NumberFormatException exception) {
            return InvalidValue.INSTANCE;
        }
    }

    private Object convertScalar(JsonNode value, DataType type) {
        return switch (type) {
            case STRING -> value.isString() ? value.asString() : InvalidValue.INSTANCE;
            case NUMBER -> value.isNumber() ? value.decimalValue().stripTrailingZeros() : InvalidValue.INSTANCE;
            case BOOLEAN -> value.isBoolean() ? value.booleanValue() : InvalidValue.INSTANCE;
            case DATE -> value.isString() ? LocalDate.parse(value.stringValue()) : InvalidValue.INSTANCE;
            case DATETIME ->
                value.isString() ? OffsetDateTime.parse(value.stringValue()).toInstant() : InvalidValue.INSTANCE;
        };
    }

    private Object resolveRelative(
            JsonNode directive, DataType type, Instant evaluatedAt, ZoneOffset evaluationOffset) {
        String relativeTo = directive.path("relativeTo").asString();
        String offsetText = directive.path("offset").asString("P0D");
        RuleValidator.DateOffset offset = RuleValidator.parseOffset(offsetText);
        if (type == DataType.DATE) {
            LocalDate base = evaluatedAt.atOffset(evaluationOffset).toLocalDate();
            Duration duration = offset.duration();
            if (duration.getNano() != 0 || duration.getSeconds() % 86_400 != 0) {
                throw new IllegalArgumentException("A DATE offset must use whole days");
            }
            return base.plus(offset.period()).plusDays(duration.getSeconds() / 86_400);
        }

        OffsetDateTime base = evaluatedAt.atOffset(evaluationOffset);
        if (relativeTo.equals("TODAY")) {
            base = base.toLocalDate().atStartOfDay().atOffset(evaluationOffset);
        }
        Period period = offset.period();
        Duration duration = offset.duration();
        return base.plus(period).plus(duration).toInstant();
    }

    private String spelExpression(ComparisonOperator operator) {

        String actualSpel = "#" + ACTUAL;
        String expectedSpel = "#" + EXPECTED;
        String valuesSpel = "#" + VALUES;
        String lowerSpel = "#" + LOWER;
        String upperSpel = "#" + UPPER;

        return switch (operator) {
            case EQUALS -> actualSpel + " == " + expectedSpel;
            case NOT_EQUALS -> actualSpel + " != " + expectedSpel;
            case GREATER_THAN -> actualSpel + " > " + expectedSpel;
            case GREATER_THAN_OR_EQUAL -> actualSpel + " >= " + expectedSpel;
            case LESS_THAN -> actualSpel + " < " + expectedSpel;
            case LESS_THAN_OR_EQUAL -> actualSpel + " <= " + expectedSpel;
            case STARTS_WITH -> actualSpel + ".startsWith(" + expectedSpel + ")";
            case ENDS_WITH -> actualSpel + ".endsWith(" + expectedSpel + ")";
            case CONTAINS -> actualSpel + ".contains(" + expectedSpel + ")";
            case IN -> valuesSpel + ".contains(" + actualSpel + ")";
            case BETWEEN -> actualSpel + " >= " + lowerSpel + " and " + actualSpel + " <= " + upperSpel;
        };
    }

    private void flatten(String prefix, JsonNode node, Map<String, JsonNode> target) {
        node.propertyStream().forEach(entry -> {
            String key = prefix.isEmpty() ? entry.getKey() : prefix + "." + entry.getKey();
            JsonNode value = entry.getValue();
            if (value.isObject()) {
                flatten(key, value, target);
            } else {
                target.put(key, value);
            }
        });
    }

    private enum InvalidValue {
        INSTANCE
    }
}
