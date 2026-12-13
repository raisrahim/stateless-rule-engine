package com.raisrahim.statelessruleengine.repository;

import com.raisrahim.statelessruleengine.model.RuleEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RuleRepository extends JpaRepository<RuleEntity, String> {}
