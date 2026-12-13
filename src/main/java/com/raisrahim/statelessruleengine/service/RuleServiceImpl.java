package com.raisrahim.statelessruleengine.service;

import com.raisrahim.statelessruleengine.api.ApiException;
import com.raisrahim.statelessruleengine.api.dto.EvaluationRequest;
import com.raisrahim.statelessruleengine.api.dto.EvaluationResponse;
import com.raisrahim.statelessruleengine.api.dto.PaginationRequest;
import com.raisrahim.statelessruleengine.api.dto.RuleListResponse;
import com.raisrahim.statelessruleengine.api.dto.RuleListResponse.PageMetadata;
import com.raisrahim.statelessruleengine.api.dto.RuleListResponse.RuleSummary;
import com.raisrahim.statelessruleengine.api.dto.RuleRequest;
import com.raisrahim.statelessruleengine.api.dto.RuleResponse;
import com.raisrahim.statelessruleengine.model.MissingValuePolicy;
import com.raisrahim.statelessruleengine.model.RuleEntity;
import com.raisrahim.statelessruleengine.repository.RuleRepository;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class RuleServiceImpl implements RuleService {
    private final RuleRepository rules;
    private final RuleValidator validator;
    private final RuleEvaluator evaluator;
    private final JsonMapper jsonMapper;

    @Override
    public RuleResponse putRule(String ruleCode, RuleRequest request) {
        String name = request.name();
        MissingValuePolicy policy = validator.validatePolicy(request.missingValuePolicy());
        validator.validateDefinition(name, request.expression());

        var existingRule = rules.findById(ruleCode);
        boolean updating = existingRule.isPresent();
        RuleEntity rule = existingRule.orElseGet(RuleEntity::new);
        rule.setRuleCode(ruleCode);
        rule.setName(name);
        rule.setMissingValuePolicy(policy);
        rule.setExpressionJson(writeJson(request.expression()));
        rule.setUpdatedAt(Instant.now());
        RuleEntity savedRule = rules.save(rule);
        log.info("{} rule {}", updating ? "Updated" : "Created", ruleCode);
        return toResponse(savedRule);
    }

    @Override
    @Transactional(readOnly = true)
    public RuleListResponse listRules(PaginationRequest pagination) {
        Pageable pageable = PageRequest.of(
                pagination.getPage(),
                pagination.getSize(),
                Sort.by(Sort.Direction.ASC, RuleEntity.RULE_CODE));
        Page<RuleEntity> rulePage = rules.findAll(pageable);
        List<RuleSummary> summaries = rulePage.getContent().stream()
                .map(rule -> new RuleSummary(
                        rule.getRuleCode(),
                        rule.getName(),
                        rule.getMissingValuePolicy(),
                        rule.getUpdatedAt()))
                .toList();
        log.debug(
                "Listed {} rule(s) from page {} of {}",
                summaries.size(),
                rulePage.getNumber(),
                rulePage.getTotalPages());
        return new RuleListResponse(
                summaries,
                new PageMetadata(
                        rulePage.getNumber(),
                        rulePage.getSize(),
                        rulePage.getTotalElements(),
                        rulePage.getTotalPages()));
    }

    @Override
    @Transactional(readOnly = true)
    public RuleResponse getRule(String ruleCode) {
        RuleEntity rule = findRule(ruleCode);
        log.debug("Retrieved rule {}", ruleCode);
        return toResponse(rule);
    }

    @Override
    public void deleteRule(String ruleCode) {
        rules.delete(findRule(ruleCode));
        log.info("Deleted rule {}", ruleCode);
    }

    @Override
    @Transactional(readOnly = true)
    public EvaluationResponse evaluate(EvaluationRequest request) {
        String ruleCode = request.ruleCode();
        log.debug("Starting evaluation for rule {}", ruleCode);
        RuleEntity rule = findRule(ruleCode);
        JsonNode facts = request.facts();
        if (!facts.isObject()) {
            throw new ApiException("INVALID_REQUEST", "The 'facts' property must be an object", HttpStatus.BAD_REQUEST);
        }

        Instant evaluatedAt;
        ZoneOffset evaluationOffset;
        String evaluatedAtValue = request.evaluatedAt();
        if (evaluatedAtValue == null) {
            evaluatedAt = Instant.now();
            evaluationOffset = ZoneOffset.UTC;
        } else {
            try {
                OffsetDateTime parsed = OffsetDateTime.parse(evaluatedAtValue);
                evaluatedAt = parsed.toInstant();
                evaluationOffset = parsed.getOffset();
            } catch (DateTimeException exception) {
                throw new ApiException(
                        "INVALID_REQUEST",
                        "'evaluatedAt' must be an ISO 8601 datetime with a timezone offset",
                        HttpStatus.BAD_REQUEST);
            }
        }

        boolean result = evaluator.evaluate(
                validator.parseStoredExpression(readJson(rule.getExpressionJson())),
                facts,
                rule.getMissingValuePolicy(),
                evaluatedAt,
                evaluationOffset);
        String evaluationId = "evl_" + UUID.randomUUID().toString().replace("-", "");
        log.debug("Completed evaluation {} for rule {}", evaluationId, ruleCode);
        return new EvaluationResponse(evaluationId, ruleCode, result, evaluatedAt);
    }

    private RuleEntity findRule(String ruleCode) {
        return rules.findById(ruleCode).orElseThrow(() -> new ApiException(
                "RULE_NOT_FOUND", "Rule '" + ruleCode + "' does not exist", HttpStatus.NOT_FOUND));
    }

    private RuleResponse toResponse(RuleEntity rule) {
        return new RuleResponse(
                rule.getRuleCode(),
                rule.getName(),
                rule.getMissingValuePolicy(),
                readJson(rule.getExpressionJson()),
                rule.getUpdatedAt());
    }

    private String writeJson(JsonNode value) {
        try {
            return jsonMapper.writeValueAsString(value);
        } catch (Exception exception) {
            throw new IllegalStateException("Could not serialize validated rule expression", exception);
        }
    }

    private JsonNode readJson(String value) {
        try {
            return jsonMapper.readTree(value);
        } catch (Exception exception) {
            throw new IllegalStateException("Could not read persisted rule expression", exception);
        }
    }
}
