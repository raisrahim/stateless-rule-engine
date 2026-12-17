package com.raisrahim.statelessruleengine.service.operator;

import com.raisrahim.statelessruleengine.model.ComparisonOperator;
import com.raisrahim.statelessruleengine.model.DataType;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Component;

@Component
public class NotEqualsOperator extends AbstractScalarOperatorStrategy {
    @Override
    public ComparisonOperator operator() {
        return ComparisonOperator.NOT_EQUALS;
    }

    @Override
    public boolean supports(DataType dataType) {
        return true;
    }

    @Override
    public boolean evaluate(Object actual, List<Object> expectedValues) {
        return !Objects.equals(actual, expectedValues.get(0));
    }
}
