package com.deepshield.repository;

import com.deepshield.entity.AnalysisResult;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.*;

public interface AnalysisResultRepository extends JpaRepository<AnalysisResult, UUID> {
    Optional<AnalysisResult> findByVideoId(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AnalysisResult a where a.video.id = :id")
    Optional<AnalysisResult> lockByVideoId(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AnalysisResult a where a.id = :id")
    Optional<AnalysisResult> lockById(@Param("id") UUID id);

    long countByPrediction(AnalysisResult.Prediction p);

    @Query("select avg(a.confidence) from AnalysisResult a")
    Double averageConfidence();
}
