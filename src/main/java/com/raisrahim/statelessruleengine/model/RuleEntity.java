package com.raisrahim.statelessruleengine.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "rules")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RuleEntity {

    public static final String RULE_CODE = "ruleCode";

    @Id
    @Column(name = "rule_code", nullable = false)
    private String ruleCode;

    @Column(name = "rule_name", nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "missing_value_policy", nullable = false)
    private MissingValuePolicy missingValuePolicy;

    @Lob
    @Column(name = "expression_json", nullable = false)
    private String expressionJson;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

}
