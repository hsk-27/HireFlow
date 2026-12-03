package com.hireflow.copilot;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface EvaluationBriefRepository extends JpaRepository<EvaluationBriefEntity, UUID> {
    Optional<EvaluationBriefEntity> findTopByApplicationIdAndCompanyIdOrderByCreatedAtDesc(UUID applicationId, UUID companyId);
}
