package com.raisrahim.statelessruleengine.api;

import com.raisrahim.statelessruleengine.api.dto.EvaluationRequest;
import com.raisrahim.statelessruleengine.api.dto.EvaluationResponse;
import com.raisrahim.statelessruleengine.service.EvaluationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/evaluations")
@RequiredArgsConstructor
@Tag(name = "Evaluations", description = "Evaluate facts against stored rules")
public class EvaluationController {
    private final EvaluationService evaluationService;

    @PostMapping
    @Operation(summary = "Evaluate facts against a rule")
    public EvaluationResponse evaluate(@Valid @RequestBody EvaluationRequest request) {
        return evaluationService.evaluate(request);
    }
}
