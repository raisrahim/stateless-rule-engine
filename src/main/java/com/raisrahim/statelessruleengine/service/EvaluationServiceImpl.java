package com.raisrahim.statelessruleengine.service;

import com.raisrahim.statelessruleengine.api.ApiException;
import com.raisrahim.statelessruleengine.api.dto.EvaluationRequest;
import com.raisrahim.statelessruleengine.api.dto.EvaluationResponse;
import com.raisrahim.statelessruleengine.model.RuleEntity;
import com.raisrahim.statelessruleengine.repository.RuleRepository;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class EvaluationServiceImpl implements EvaluationService {
    private final RuleRepository rules;
    private final RuleValidator validator;
    private final RuleEvaluator evaluator;
    private final JsonMapper jsonMapper;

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

    private JsonNode readJson(String value) {
        try {
            return jsonMapper.readTree(value);
        } catch (Exception exception) {
            throw new IllegalStateException("Could not read persisted rule expression", exception);
        }
    }
}
