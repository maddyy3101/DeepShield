package com.deepshield.repository;

import com.deepshield.entity.AnalysisResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.*;

public interface AnalysisResultRepository extends JpaRepository<AnalysisResult, UUID> {
    Optional<AnalysisResult> findByVideoId(UUID id);

    long countByPrediction(AnalysisResult.Prediction p);

    @Query("select avg(a.confidence) from AnalysisResult a")
    Double averageConfidence();
}
