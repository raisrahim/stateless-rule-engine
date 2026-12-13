package com.raisrahim.statelessruleengine.service;

import com.raisrahim.statelessruleengine.api.dto.EvaluationRequest;
import com.raisrahim.statelessruleengine.api.dto.EvaluationResponse;

public interface EvaluationService {
    EvaluationResponse evaluate(EvaluationRequest request);
}
