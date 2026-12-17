package com.raisrahim.statelessruleengine.service.operator;

import com.raisrahim.statelessruleengine.model.ComparisonOperator;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class StartsWithOperator extends AbstractStringOperator {
    @Override
    public ComparisonOperator operator() {
        return ComparisonOperator.STARTS_WITH;
    }

    @Override
    public boolean evaluate(Object actual, List<Object> expectedValues) {
        return string(actual).startsWith(string(expectedValues.get(0)));
    }
}
