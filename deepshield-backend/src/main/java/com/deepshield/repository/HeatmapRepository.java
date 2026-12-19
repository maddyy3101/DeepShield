package com.deepshield.repository;

import com.deepshield.entity.Heatmap;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface HeatmapRepository extends JpaRepository<Heatmap, UUID> {
    List<Heatmap> findByAnalysisResultIdOrderByFrameNumberAscIdAsc(UUID id);
}
