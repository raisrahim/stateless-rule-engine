package com.raisrahim.statelessruleengine.model;

import java.util.List;

public record GroupNode(LogicalOperator logicalOperator, List<RuleNode> conditions) implements RuleNode {}
