package com.deepshield.repository;

import com.deepshield.entity.Report;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportRepository extends JpaRepository<Report, UUID> {
    Optional<Report> findByAnalysisResultId(UUID analysisId);
}
