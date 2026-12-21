package com.krachelfahd.kguard.repository;

import com.krachelfahd.kguard.model.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;

public interface RiskAssessmentRepository extends JpaRepository<RiskAssessment,String> {
    List<RiskAssessment> findByAccountIdAndCreatedAtAfter(String accountId,Instant after);
    List<RiskAssessment> findByAccountId(String accountId);
    List<RiskAssessment> findByReviewStatus(ReviewStatus status);
}
