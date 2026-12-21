package com.raisrahim.statelessruleengine.service.operator;

import com.raisrahim.statelessruleengine.model.ComparisonOperator;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class LessThanOperator extends RelationalOperator {
    @Override
    public ComparisonOperator operator() {
        return ComparisonOperator.LESS_THAN;
    }

    @Override
    public boolean evaluate(Object actual, List<Object> expectedValues) {
        return OperatorValues.compare(actual, expectedValues.get(0)) < 0;
    }
}
