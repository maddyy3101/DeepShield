package com.deepshield.repository;

import com.deepshield.entity.User;
import com.deepshield.entity.Video;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.*;

public interface VideoRepository extends JpaRepository<Video, UUID> {
    boolean existsByFileHash(String fileHash);

    long countByAnalysisStatus(Video.AnalysisStatus s);

    List<Video> findByUploadedByOrderByUploadTimeDesc(User user);

    @Query(value = "select to_char(upload_time, 'YYYY-MM'), count(*) from videos "
            + "where upload_time >= (current_date - interval '12 months') group by 1 order by 1", nativeQuery = true)
    List<Object[]> countUploadsByMonth();
}
