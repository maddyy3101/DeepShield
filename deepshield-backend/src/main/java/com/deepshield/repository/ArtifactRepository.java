package com.deepshield.repository;

import com.deepshield.entity.Artifact;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.*;

public interface ArtifactRepository extends JpaRepository<Artifact, UUID> {
    List<Artifact> findByAnalysisResultId(UUID id);

    @Query("select a.type, count(a) from Artifact a where a.detected = true group by a.type")
    List<Object[]> countDetectedByType();
}
