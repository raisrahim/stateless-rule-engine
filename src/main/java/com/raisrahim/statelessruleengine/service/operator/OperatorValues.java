package com.raisrahim.statelessruleengine.service.operator;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

final class OperatorValues {
    private OperatorValues() {}

    static int compare(Object actual, Object expected) {
        if (actual instanceof BigDecimal left && expected instanceof BigDecimal right) {
            return left.compareTo(right);
        }
        if (actual instanceof LocalDate left && expected instanceof LocalDate right) {
            return left.compareTo(right);
        }
        if (actual instanceof Instant left && expected instanceof Instant right) {
            return left.compareTo(right);
        }
        throw new IllegalArgumentException("Values are not comparable");
    }
}
