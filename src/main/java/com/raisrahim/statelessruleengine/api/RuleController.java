package com.raisrahim.statelessruleengine.api;

import com.raisrahim.statelessruleengine.api.dto.EvaluationRequest;
import com.raisrahim.statelessruleengine.api.dto.EvaluationResponse;
import com.raisrahim.statelessruleengine.api.dto.PaginationRequest;
import com.raisrahim.statelessruleengine.api.dto.RuleListResponse;
import com.raisrahim.statelessruleengine.api.dto.RuleRequest;
import com.raisrahim.statelessruleengine.api.dto.RuleResponse;
import com.raisrahim.statelessruleengine.service.RuleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/rules")
@RequiredArgsConstructor
@Tag(name = "Rules", description = "Create, retrieve, update, delete, and evaluate rules")
public class RuleController {
    private final RuleService ruleService;

    @PutMapping("/{ruleCode}")
    @Operation(summary = "Create or replace a rule")
    public RuleResponse putRule(@PathVariable String ruleCode, @Valid @RequestBody RuleRequest request) {
        return ruleService.putRule(ruleCode, request);
    }

    @GetMapping
    @Operation(summary = "List rules with pagination")
    public RuleListResponse listRules(
            @ParameterObject
            @Valid @ModelAttribute PaginationRequest pagination) {
        return ruleService.listRules(pagination);
    }

    @GetMapping("/{ruleCode}")
    @Operation(summary = "Get a rule definition")
    public RuleResponse getRule(@PathVariable String ruleCode) {
        return ruleService.getRule(ruleCode);
    }

    @DeleteMapping("/{ruleCode}")
    @Operation(summary = "Delete a rule")
    public ResponseEntity<Void> deleteRule(@PathVariable String ruleCode) {
        ruleService.deleteRule(ruleCode);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{ruleCode}/evaluations")
    @Operation(summary = "Evaluate facts against a rule")
    public EvaluationResponse evaluate(
            @PathVariable String ruleCode,
            @Valid @RequestBody EvaluationRequest request) {
        return ruleService.evaluate(ruleCode, request);
    }
}
