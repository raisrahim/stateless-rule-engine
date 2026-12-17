package com.raisrahim.statelessruleengine.service.operator;

import com.raisrahim.statelessruleengine.model.ComparisonOperator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class OperatorStrategyRegistry {
    private final Map<ComparisonOperator, OperatorStrategy> strategies;

    public OperatorStrategyRegistry(List<OperatorStrategy> strategies) {
        Map<ComparisonOperator, OperatorStrategy> byOperator = new EnumMap<>(ComparisonOperator.class);
        for (OperatorStrategy strategy : strategies) {
            OperatorStrategy previous = byOperator.put(strategy.operator(), strategy);
            if (previous != null) {
                throw new IllegalStateException("Multiple strategies registered for " + strategy.operator());
            }
        }
        for (ComparisonOperator operator : ComparisonOperator.values()) {
            if (!byOperator.containsKey(operator)) {
                throw new IllegalStateException("No strategy registered for " + operator);
            }
        }
        this.strategies = Map.copyOf(byOperator);
    }

    public OperatorStrategy get(ComparisonOperator operator) {
        OperatorStrategy strategy = strategies.get(operator);
        if (strategy == null) {
            throw new IllegalStateException("No strategy registered for " + operator);
        }
        return strategy;
    }
}
