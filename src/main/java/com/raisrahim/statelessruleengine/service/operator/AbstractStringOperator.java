package com.raisrahim.statelessruleengine.service.operator;

import com.raisrahim.statelessruleengine.model.DataType;

abstract class AbstractStringOperator extends AbstractScalarOperatorStrategy {
    @Override
    public boolean supports(DataType dataType) {
        return dataType == DataType.STRING;
    }

    static String string(Object value) {
        return (String) value;
    }
}
