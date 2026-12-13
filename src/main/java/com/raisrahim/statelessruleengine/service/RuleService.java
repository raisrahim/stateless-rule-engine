package com.raisrahim.statelessruleengine.service;

import com.raisrahim.statelessruleengine.api.dto.EvaluationRequest;
import com.raisrahim.statelessruleengine.api.dto.EvaluationResponse;
import com.raisrahim.statelessruleengine.api.dto.PaginationRequest;
import com.raisrahim.statelessruleengine.api.dto.RuleListResponse;
import com.raisrahim.statelessruleengine.api.dto.RuleRequest;
import com.raisrahim.statelessruleengine.api.dto.RuleResponse;

public interface RuleService {
    RuleResponse putRule(String ruleCode, RuleRequest request);

    RuleListResponse listRules(PaginationRequest pagination);

    RuleResponse getRule(String ruleCode);

    void deleteRule(String ruleCode);

    EvaluationResponse evaluate(String ruleCode, EvaluationRequest request);
}
