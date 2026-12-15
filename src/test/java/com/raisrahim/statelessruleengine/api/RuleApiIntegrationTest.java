package com.raisrahim.statelessruleengine.api;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class RuleApiIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Test
    void managesAndEvaluatesNestedRuleWithRelativeTime() throws Exception {
        mockMvc.perform(put("/api/v1/rules/ACCESS")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Portal access",
                                  "expression": {
                                    "logicalOperator": "AND",
                                    "conditions": [
                                      {"field": "user.active", "dataType": "BOOLEAN", "operator": "EQUALS", "value": true},
                                      {"field": "user.expires", "dataType": "DATETIME", "operator": "GREATER_THAN_OR_EQUAL",
                                       "value": {"relativeTo": "NOW", "offset": "P7D"}}
                                    ]
                                  }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ruleCode", is("ACCESS")))
                .andExpect(jsonPath("$.missingValuePolicy", is("FAIL_CLOSED")));

        mockMvc.perform(post("/api/v1/evaluations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "ruleCode": "ACCESS",
                                  "facts": {
                                    "user": {
                                      "active": true,
                                      "expires": "2026-12-20T05:36:00Z"
                                    }
                                  },
                                  "evaluatedAt": "2026-12-13T05:36:00Z"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result", is(true)))
                .andExpect(jsonPath("$.ruleCode", is("ACCESS")))
                .andExpect(jsonPath("$.evaluationId").exists())
                .andExpect(jsonPath("$.evaluatedAt").exists());

        mockMvc.perform(get("/api/v1/rules/ACCESS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Portal access")));
        mockMvc.perform(get("/api/v1/rules"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rules[0].ruleCode", is("ACCESS")))
                .andExpect(jsonPath("$.rules[0].updatedAt").exists())
                .andExpect(jsonPath("$.page.totalElements").exists())
                .andExpect(jsonPath("$.page.totalPages").exists());
        mockMvc.perform(delete("/api/v1/rules/ACCESS")).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/rules/ACCESS"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title", is("Not Found")))
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.errorCode", is("RULE_NOT_FOUND")));
    }

    @Test
    void rejectsUnsupportedOperatorAndOffsetlessDatetime() throws Exception {
        mockMvc.perform(put("/api/v1/rules/BAD_OPERATOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Bad","expression":{"field":"active","dataType":"BOOLEAN",
                                 "operator":"STARTS_WITH","value":"yes"}}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title", is("Bad Request")))
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.errorCode", is("RULE_VALIDATION_FAILED")));

        mockMvc.perform(put("/api/v1/rules/BAD_DATE")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Bad date","expression":{"field":"expires","dataType":"DATETIME",
                                 "operator":"EQUALS","value":"2026-12-20T05:36:00"}}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title", is("Bad Request")))
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.errorCode", is("INVALID_DATETIME_FORMAT")));
    }

    @Test
    void rejectsBetweenValuesWhenLowerBoundIsNotLessThanUpperBound() throws Exception {
        mockMvc.perform(put("/api/v1/rules/INVALID_BETWEEN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Invalid range","expression":{"field":"age","dataType":"NUMBER",
                                 "operator":"BETWEEN","value":[25,18]}}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title", is("Bad Request")))
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.errorCode", is("RULE_VALIDATION_FAILED")));
    }

    @Test
    void failsOpenOnlyForMissingValuesAndNotForWrongRuntimeTypes() throws Exception {
        mockMvc.perform(put("/api/v1/rules/OPEN_POLICY")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Open policy","missingValuePolicy":"FAIL_OPEN",
                                 "expression":{"field":"age","dataType":"NUMBER","operator":"GREATER_THAN","value":18}}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/evaluations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ruleCode\":\"OPEN_POLICY\",\"facts\":{}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result", is(true)));

        mockMvc.perform(post("/api/v1/evaluations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ruleCode\":\"OPEN_POLICY\",\"facts\":{\"age\":\"21\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result", is(false)));
    }

    @Test
    void treatsSpelPayloadInRuleValueAsLiteralData() throws Exception {
        String propertyKey = "stateless-rule-engine.spel-probe-" + UUID.randomUUID();
        String previousValue = System.getProperty(propertyKey);
        System.clearProperty(propertyKey);

        try {
            String payload = "T(java.lang.System).setProperty('" + propertyKey + "', 'executed')";
            mockMvc.perform(put("/api/v1/rules/SPEL_PAYLOAD")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"name":"SpEL payload","expression":{"field":"value","dataType":"STRING",
                                     "operator":"EQUALS","value":"%s"}}
                                    """.formatted(payload)))
                    .andExpect(status().isOk());

            mockMvc.perform(post("/api/v1/evaluations")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"ruleCode\":\"SPEL_PAYLOAD\",\"facts\":{\"value\":\"executed\"}}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.result", is(false)));

            assertNull(System.getProperty(propertyKey));
        } finally {
            if (previousValue == null) {
                System.clearProperty(propertyKey);
            } else {
                System.setProperty(propertyKey, previousValue);
            }
        }
    }

    @Test
    void supportsInBetweenAndDotNotationFacts() throws Exception {
        mockMvc.perform(put("/api/v1/rules/ELIGIBILITY")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Eligibility",
                                  "expression": {
                                    "logicalOperator": "AND",
                                    "conditions": [
                                      {"field": "user.age", "dataType": "NUMBER", "operator": "BETWEEN", "value": [18, 25]},
                                      {"field": "user.role", "dataType": "STRING", "operator": "IN", "value": ["ENGINEER", "ADMIN"]}
                                    ]
                                  }
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/evaluations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ruleCode\":\"ELIGIBILITY\",\"facts\":{\"user.age\":21.0,\"user.role\":\"ENGINEER\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result", is(true)));
    }

    @Test
    void validatesRequestDtosBeforeCallingTheService() throws Exception {
        mockMvc.perform(put("/api/v1/rules/INVALID_REQUEST")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\" \",\"expression\":{}}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.title", is("Bad Request")))
                .andExpect(jsonPath("$.errorCode", is("BAD_REQUEST")));

        mockMvc.perform(post("/api/v1/evaluations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"facts\":{}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.title", is("Bad Request")))
                .andExpect(jsonPath("$.errorCode", is("BAD_REQUEST")));

        mockMvc.perform(put("/api/v1/rules/VALIDATION")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Validation","expression":{"field":"active","dataType":"BOOLEAN",
                                 "operator":"EQUALS","value":true}}
                                """))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/evaluations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ruleCode\":\"VALIDATION\",\"facts\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.title", is("Bad Request")))
                .andExpect(jsonPath("$.errorCode", is("BAD_REQUEST")));
    }

    @Test
    void exposesOpenApiDocumentationForRuleEndpoints() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/rules/{ruleCode}'].put").exists())
                .andExpect(jsonPath("$.paths['/api/v1/evaluations'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/rules'].get.parameters[*].name")
                        .value(containsInAnyOrder("page", "size")));
    }

    @Test
    void paginatesRulesWithZeroBasedPagesAndDefaultSize() throws Exception {
        for (String code : new String[] {"PAGE_A", "PAGE_B"}) {
            mockMvc.perform(put("/api/v1/rules/" + code)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"name":"Paged rule","expression":{"field":"active","dataType":"BOOLEAN",
                                     "operator":"EQUALS","value":true}}
                                    """))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(get("/api/v1/rules"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.number", is(0)))
                .andExpect(jsonPath("$.page.size", is(10)))
                .andExpect(jsonPath("$.page.totalElements").value(greaterThanOrEqualTo(2)));

        mockMvc.perform(get("/api/v1/rules").param("page", "1").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.number", is(1)))
                .andExpect(jsonPath("$.page.size", is(1)))
                .andExpect(jsonPath("$.rules", hasSize(1)))
                .andExpect(jsonPath("$.page.totalPages").value(greaterThanOrEqualTo(2)));
    }

    @Test
    void rejectsInvalidPaginationParameters() throws Exception {
        mockMvc.perform(get("/api/v1/rules").param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.title", is("Bad Request")))
                .andExpect(jsonPath("$.errorCode", is("BAD_REQUEST")));

        mockMvc.perform(get("/api/v1/rules").param("size", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.title", is("Bad Request")))
                .andExpect(jsonPath("$.errorCode", is("BAD_REQUEST")));

        mockMvc.perform(get("/api/v1/rules").param("size", "2001"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.title", is("Bad Request")))
                .andExpect(jsonPath("$.errorCode", is("BAD_REQUEST")));
    }
}
