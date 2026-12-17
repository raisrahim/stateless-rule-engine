package com.raisrahim.statelessruleengine.service.operator;

import com.raisrahim.statelessruleengine.model.ComparisonOperator;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class GreaterThanOrEqualOperator extends RelationalOperator {
    @Override
    public ComparisonOperator operator() {
        return ComparisonOperator.GREATER_THAN_OR_EQUAL;
    }

    @Override
    public boolean evaluate(Object actual, List<Object> expectedValues) {
        return OperatorValues.compare(actual, expectedValues.get(0)) >= 0;
    }
}
