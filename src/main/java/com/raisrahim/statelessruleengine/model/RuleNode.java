package com.raisrahim.statelessruleengine.model;

public sealed interface RuleNode permits GroupNode, ConditionNode {}
