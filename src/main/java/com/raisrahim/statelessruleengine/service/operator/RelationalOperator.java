package com.raisrahim.statelessruleengine.service.operator;

import com.raisrahim.statelessruleengine.model.DataType;

abstract class RelationalOperator extends AbstractScalarOperatorStrategy {
    @Override
    public boolean supports(DataType dataType) {
        return dataType == DataType.NUMBER || dataType == DataType.DATE || dataType == DataType.DATETIME;
    }
}
