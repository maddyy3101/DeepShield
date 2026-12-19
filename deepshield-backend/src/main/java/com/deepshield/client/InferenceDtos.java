package com.deepshield.client;

import java.util.*;

public final class InferenceDtos {
    public record Progress(int percent, String stage, Boolean failed) {
    }

    private InferenceDtos() {
    }

    public record PhotoMeasurements(Map<String, Double> artifactScores) {
    }

    public record Response(String prediction, double confidence, List<String> heatmapImages,
            List<Integer> suspiciousFrames, Map<String, Boolean> artifacts, Map<String, Object> metrics,
            String modelVersion) {
    }
}
