package com.deepshield.config;

import com.deepshield.mapper.AnalysisResultMapper;
import com.deepshield.mapper.AnalysisResultMapperImpl;
import com.deepshield.mapper.ArtifactMapper;
import com.deepshield.mapper.ArtifactMapperImpl;
import com.deepshield.mapper.HeatmapMapper;
import com.deepshield.mapper.HeatmapMapperImpl;
import com.deepshield.mapper.UserMapper;
import com.deepshield.mapper.UserMapperImpl;
import com.deepshield.mapper.VideoMapper;
import com.deepshield.mapper.VideoMapperImpl;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MapperConfig {
    @Bean
    public UserMapper userMapper() {
        return new UserMapperImpl();
    }

    @Bean
    public VideoMapper videoMapper() {
        return new VideoMapperImpl();
    }

    @Bean
    public AnalysisResultMapper analysisResultMapper() {
        return new AnalysisResultMapperImpl();
    }

    @Bean
    public ArtifactMapper artifactMapper() {
        return new ArtifactMapperImpl();
    }

    @Bean
    public HeatmapMapper heatmapMapper() {
        return new HeatmapMapperImpl();
    }
}
