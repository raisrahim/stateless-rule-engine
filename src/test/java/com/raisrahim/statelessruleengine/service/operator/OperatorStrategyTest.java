package com.raisrahim.statelessruleengine.service.operator;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.raisrahim.statelessruleengine.model.DataType;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class OperatorStrategyTest {
    @Test
    void evaluatesStringNumericAndDateOperatorsNatively() {
        assertTrue(new EqualsOperator().evaluate("rule", List.of("rule")));
        assertTrue(new NotEqualsOperator().evaluate("rule", List.of("other")));
        assertTrue(new GreaterThanOperator().evaluate(new BigDecimal("4"), List.of(new BigDecimal("3"))));
        assertTrue(new GreaterThanOrEqualOperator().evaluate(Instant.EPOCH, List.of(Instant.EPOCH)));
        assertTrue(new LessThanOperator().evaluate(LocalDate.of(2026, 1, 1), List.of(LocalDate.of(2026, 2, 1))));
        assertTrue(new LessThanOrEqualOperator().evaluate(new BigDecimal("2"), List.of(new BigDecimal("2"))));
        assertTrue(new StartsWithOperator().evaluate("engineer", List.of("eng")));
        assertTrue(new EndsWithOperator().evaluate("engineer", List.of("eer")));
        assertTrue(new ContainsOperator().evaluate("engineer", List.of("gin")));
        assertTrue(new InOperator().evaluate("engineer", List.of("admin", "engineer")));
        assertTrue(new BetweenOperator().evaluate(new BigDecimal("5"), List.of(new BigDecimal("1"), new BigDecimal("5"))));

        assertFalse(new EqualsOperator().evaluate("rule", List.of("other")));
        assertFalse(new BetweenOperator().evaluate(new BigDecimal("6"), List.of(new BigDecimal("1"), new BigDecimal("5"))));
    }

    @Test
    void operatorStrategiesDeclareTheirSupportedDataTypes() {
        assertTrue(new EqualsOperator().supports(DataType.BOOLEAN));
        assertTrue(new GreaterThanOperator().supports(DataType.DATETIME));
        assertFalse(new GreaterThanOperator().supports(DataType.STRING));
        assertTrue(new StartsWithOperator().supports(DataType.STRING));
        assertFalse(new StartsWithOperator().supports(DataType.NUMBER));
        assertTrue(new InOperator().supports(DataType.DATE));
        assertFalse(new InOperator().supports(DataType.BOOLEAN));
        assertTrue(new BetweenOperator().supports(DataType.NUMBER));
        assertFalse(new BetweenOperator().supports(DataType.STRING));
    }
}
