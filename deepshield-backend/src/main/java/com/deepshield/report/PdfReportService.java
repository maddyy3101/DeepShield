package com.deepshield.report;

import com.deepshield.entity.*;
import com.deepshield.exception.Exceptions.StorageException;
import com.deepshield.repository.ArtifactRepository;
import com.deepshield.repository.AuditLogRepository;
import com.deepshield.repository.HeatmapRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lowagie.text.DocumentException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import static com.deepshield.report.PdfLayout.Row;

@Service
public class PdfReportService {
    private static final String MISSING = "Not recorded";
    private static final String FORMAT_VERSION = "Report format 1.1";
    private static final int AUDIT_LIMIT = 50;
    private static final int HEATMAP_LIMIT = 8;
    private static final DateTimeFormatter UTC = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss 'UTC'")
            .withLocale(Locale.ROOT).withZone(ZoneOffset.UTC);
    private static final Set<String> AUDIT_ACTIONS = Set.of("UPLOAD", "ANALYSIS", "DOWNLOAD_REPORT", "DELETE");
    private static final Set<String> DISPLAYED_METRICS = Set.of("imageWidth", "imageHeight", "framesAnalyzed",
            "facesDetected", "facesAnalyzed", "inputSize", "threshold", "backboneSource", "binaryHeadSource",
            "frameScores", "faceBoxes", "modelSignal", "artifactScores", "headsUntrained");
    private static final String UNTRAINED_WARNING = "The DFDC classifier head was not loaded; the verdict is not reliable.";
    private static final Map<String, String> PARAMETER_NAMES = Map.ofEntries(
            Map.entry("framesAnalyzed", "Frames analysed"), Map.entry("facesAnalyzed", "Faces analysed"),
            Map.entry("facesDetected", "Faces detected"), Map.entry("mediaType", "Media type"),
            Map.entry("untrainedLayersUsed", "Untrained layers used"), Map.entry("inputSize", "Input size"),
            Map.entry("imageWidth", "Image width"), Map.entry("imageHeight", "Image height"),
            Map.entry("threshold", "Decision threshold"), Map.entry("videoInfo", "Video properties"),
            Map.entry("durationSec", "Duration (seconds)"), Map.entry("fps", "Frame rate (fps)"),
            Map.entry("width", "Width"), Map.entry("height", "Height"), Map.entry("frameCount", "Source frame count"));
    private static final List<Statistic> STATISTICS = List.of(
            new Statistic("Brightness deviation", "lighting", Artifact.Type.LIGHTING),
            new Statistic("Frequency energy", "fft", Artifact.Type.FREQUENCY),
            new Statistic("Frame-score variability", "eyeBlink", Artifact.Type.EYE_BLINK),
            new Statistic("Brightness variability", "headPose", Artifact.Type.HEAD_POSE),
            new Statistic("Blend of frequency and score variability", "blending", Artifact.Type.FACE_BLENDING));

    private final ArtifactRepository artifacts;
    private final HeatmapRepository heatmaps;
    private final AuditLogRepository audit;
    private final ReportImages images;
    private final ObjectMapper json;
    private final PdfLayout.Fonts fonts;

    public PdfReportService(ArtifactRepository artifacts, HeatmapRepository heatmaps, AuditLogRepository audit,
                            ReportImages images, ObjectMapper json) throws IOException, DocumentException {
        this.artifacts = artifacts;
        this.heatmaps = heatmaps;
        this.audit = audit;
        this.images = images;
        this.json = json;
        this.fonts = PdfLayout.Fonts.load();
    }

    public byte[] generate(AnalysisResult analysis, User requester, Instant generatedAt) {
        Video media = analysis.getVideo();
        UUID id = analysis.getId();
        boolean photo = media.getMediaType() == Video.MediaType.IMAGE;
        Map<String, Object> metrics = analysis.metricsAsMap(json);
        List<Heatmap> storedMaps = heatmaps.findByAnalysisResultIdOrderByFrameNumberAscIdAsc(id);
        var scores = scores(metrics, storedMaps);
        var output = new ByteArrayOutputStream();
        try (var pdf = new PdfLayout(fonts, output, id.toString().substring(0, 8), time(generatedAt),
                photo ? "Photo deepfake analysis and evidence" : "Video deepfake analysis and evidence")) {
            summary(pdf, analysis, requester, generatedAt, photo, metrics, scores.size());
            evidence(pdf, media, photo, metrics);
            analysisDetails(pdf, analysis, photo, metrics);

            findings(pdf, photo, metrics, scores);
            visualEvidence(pdf, photo, storedMaps, scores);

            methodology(pdf, photo, metrics);
            custody(pdf, media.getId(), id);
            appendix(pdf, metrics);
            if (!photo) statistics(pdf, id, metrics);

            pdf.newPage();
            integrity(pdf, analysis, generatedAt);
        } catch (RuntimeException e) {
            throw new StorageException("Could not generate PDF report", e);
        }
        return output.toByteArray();
    }

    private void summary(PdfLayout pdf, AnalysisResult analysis, User requester, Instant generatedAt, boolean photo,
                         Map<String, Object> metrics, int selected) {
        pdf.title("Deepfake Analysis Report");
        pdf.data(null, "Report details", List.of(
                new Row("Report ID", display(analysis.getId()), true),
                new Row("Case ID", display(analysis.getVideo().getId()), true),
                new Row("Generated at", time(generatedAt)),
                new Row("Generated for", person(requester, true, true))));
        var prediction = analysis.getPrediction() == null ? AnalysisResult.Prediction.INCONCLUSIVE : analysis.getPrediction();
        boolean untrained = "untrained".equals(metrics.get("binaryHeadSource"));
        boolean trained = photo || "dfdc-trained".equals(metrics.get("binaryHeadSource"));
        String explanation = switch (prediction) {
            case FAKE, REAL -> photo
                    ? (prediction == AnalysisResult.Prediction.FAKE
                            ? "The highest estimated manipulation probability among the analysed faces."
                            : "One minus the highest estimated manipulation probability among the analysed faces.")
                    : trained
                            ? "The video-level probability assigned to the predicted class."
                            : "The video-level softmax score assigned to the predicted class.";
            case INCONCLUSIVE -> "The analysis did not yield a REAL or FAKE verdict.";
        };
        var summary = new ArrayList<>(List.of("Verdict confidence: " + percent(analysis.getConfidence()) + ". " + explanation));
        if (!photo) {
            String mean = percent(metrics.get("modelSignal"));
            summary.add("Mean score across all analysed frames: " + mean + ". "
                    + (trained ? "This averages the individual frame probabilities for manipulation."
                            : "This averages the individual frame scores and is capped at 100%."));
        }
        summary.add("This is a model estimate, not proof of authenticity or manipulation. "
                + "It should be reviewed by a qualified examiner.");
        if (!photo && (metrics.containsKey("framesAnalyzed") || selected > 0)) {
            summary.add("Frames sampled: " + display(metrics.get("framesAnalyzed")) + ". Frames scored: "
                    + display(metrics.get("facesDetected")) + ". Frames selected for review: "
                    + (selected > 0 ? selected : MISSING) + ".");
        }
        pdf.summary("1. Executive summary", prediction.name(), untrained ? UNTRAINED_WARNING : null, summary);
    }

    private void evidence(PdfLayout pdf, Video media, boolean photo, Map<String, Object> metrics) {
        var rows = new ArrayList<>(List.of(
                new Row("File name", display(media.getOriginalFileName())),
                new Row("Media type", photo ? "Photo" : "Video"),
                new Row("File size", size(media.getFileSize())),
                new Row("SHA-256", display(media.getFileHash()), true),
                new Row("Uploaded at", time(media.getUploadTime())),
                new Row("Uploaded by", person(media.getUploadedBy(), false, true))));
        Map<?, ?> videoInfo = !photo && metrics.get("videoInfo") instanceof Map<?, ?> info ? info : Map.of();
        String duration = mediaProperty(media.getDuration(), videoInfo.get("durationSec"), " s");
        String frameRate = mediaProperty(media.getFps(), videoInfo.get("fps"), " fps");
        String resolution = display(media.getResolution());
        var width = positive(videoInfo.get("width"));
        var height = positive(videoInfo.get("height"));
        if (MISSING.equals(resolution) && width != null && height != null) {
            resolution = width.intValue() + " × " + height.intValue();
        }
        if (!MISSING.equals(duration)) rows.add(new Row("Duration", duration));
        if (!MISSING.equals(frameRate)) rows.add(new Row(photo ? "Capture rate (fps)" : "Frame rate", frameRate));
        if (!MISSING.equals(resolution)) rows.add(new Row("Resolution", resolution));
        if (MISSING.equals(duration) && MISSING.equals(frameRate) && MISSING.equals(resolution)) {
            rows.add(new Row("Media properties", MISSING));
        }
        if (photo) {
            rows.add(new Row("Image width", display(metrics.get("imageWidth"))));
            rows.add(new Row("Image height", display(metrics.get("imageHeight"))));
        }
        pdf.data("2. Evidence details", "Evidence field", rows);
    }

    private void analysisDetails(PdfLayout pdf, AnalysisResult analysis, boolean photo, Map<String, Object> metrics) {
        var rows = new ArrayList<>(List.of(
                new Row("Analysed at", time(analysis.getCreatedAt())),
                new Row("Processing time", decimal(analysis.getProcessingTime() == null
                        ? null : analysis.getProcessingTime() / 1000.0, " s")),
                new Row("Model version", display(analysis.getModelVersion())),
                new Row("Detector", switch (display(metrics.get("binaryHeadSource"))) {
                    case "dfdc-trained" -> "DFDC-trained face-manipulation classifier";
                    case "untrained" -> "Untrained classification head";
                    default -> MISSING;
                }),
                new Row("Backbone", display(metrics.get("backboneSource"))),
                new Row("Face detector", "MTCNN"),
                new Row("Input size", photo ? display(metrics.get("inputSize")) : "224 × 224 pixels"),
                photo ? new Row("Decision threshold", percent(metrics.get("threshold")))
                        : new Row("Predicted class", "The class with the higher probability (no separate threshold)")));
        if (photo) {
            rows.add(new Row("Faces detected", display(metrics.get("facesDetected"))));
            rows.add(new Row("Faces analysed", display(metrics.get("facesAnalyzed"))));
        } else {
            rows.add(new Row("Frames sampled", display(metrics.get("framesAnalyzed"))));
        }
        pdf.data("3. Analysis details", "Analysis field", rows);
    }

    private Map<Integer, Double> scores(Map<String, Object> metrics, List<Heatmap> heatmaps) {
        var values = new TreeMap<Integer, Double>();
        if (metrics.get("frameScores") instanceof Map<?, ?> recorded) {
            recorded.forEach((key, value) -> {
                if (key instanceof String number && number.matches("[0-9]{1,9}") && score(value) != null) {
                    values.put(Integer.parseInt(number), score(value));
                }
            });
        }
        for (Heatmap heatmap : heatmaps) {
            int number = heatmap.getFrameNumber();
            values.putIfAbsent(number, heatmapScore(heatmap.getDescription()));
        }
        return values;
    }

    private Double heatmapScore(String description) {
        if (description == null) return null;
        try {
            var node = json.readTree(description).path("score");
            return node.isNumber() ? score(node.doubleValue()) : null;
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    private void findings(PdfLayout pdf, boolean photo, Map<String, Object> metrics,
                          Map<Integer, Double> scores) {
        if (scores.isEmpty()) {
            pdf.sectionText("4. Findings", photo ? "Face scores: " + MISSING : "Selected frame scores: " + MISSING);
        } else {
            Map<?, ?> boxes = metrics.get("faceBoxes") instanceof Map<?, ?> map ? map : Map.of();
            var entries = scores.entrySet().stream();
            if (!photo) entries = entries.sorted(Map.Entry.<Integer, Double>comparingByValue(
                    Comparator.nullsLast(Comparator.reverseOrder())).thenComparing(Map.Entry.comparingByKey()));
            var rows = entries.map(entry -> {
                int number = entry.getKey();
                String value = percent(entry.getValue());
                return photo ? new String[] {label(true, number), value, display(boxes.get(Integer.toString(number)))}
                        : new String[] {Integer.toString(number), value};
            }).toList();
            Object analysed = metrics.get("facesDetected");
            String highest = analysed instanceof Number count && count.intValue() >= scores.size()
                    ? "Highest-scoring frames (" + scores.size() + " of " + count.intValue() + " analysed)"
                    : "Highest-scoring frames";
            pdf.grid(photo ? "4. Findings" : "4. Findings · " + highest,
                    photo ? new String[] {"Face", "Score", "Face crop box"} : new String[] {"Frame", "Score"},
                    photo ? new float[] {1, 1, 2} : new float[] {2, 1}, rows);
        }
    }

    private void statistics(PdfLayout pdf, UUID id, Map<String, Object> metrics) {
        Map<?, ?> recorded = metrics.get("artifactScores") instanceof Map<?, ?> map ? map : Map.of();
        var saved = new EnumMap<Artifact.Type, Double>(Artifact.Type.class);
        for (Artifact artifact : artifacts.findByAnalysisResultId(id)) {
            if (artifact.getType() != null) saved.put(artifact.getType(), artifact.getConfidence());
        }
        var rows = new ArrayList<Row>();
        for (Statistic statistic : STATISTICS) {
            Double value = score(recorded.get(statistic.key()));
            if (value == null) value = score(saved.get(statistic.type()));
            if (value != null) rows.add(new Row(statistic.label(), String.format(Locale.ROOT, "%.2f", value)));
        }
        if (!rows.isEmpty()) {
            pdf.data("Supplementary image statistics (not used in the verdict)", "Statistic", rows,
                    "These are fixed formulas computed from the sampled face crops. "
                            + "They are not trained classifiers and do not influence the verdict.");
        }
    }

    private record Statistic(String label, String key, Artifact.Type type) {}

    private void visualEvidence(PdfLayout pdf, boolean photo, List<Heatmap> heatmaps, Map<Integer, Double> scores) {
        if (heatmaps.isEmpty()) {
            pdf.sectionText("5. Visual evidence", "No visual evidence was produced for this analysis.");
            return;
        }
        var figures = heatmaps.stream().sorted(Comparator
                .comparing((Heatmap map) -> scores.get(map.getFrameNumber()),
                        Comparator.nullsLast(Comparator.reverseOrder())).thenComparingInt(Heatmap::getFrameNumber))
                .limit(HEATMAP_LIMIT).map(map -> {
                    String caption = label(photo, map.getFrameNumber()) + ", score " + percent(scores.get(map.getFrameNumber()));
                    return new PdfLayout.Figure(caption, images.original(map.getImagePath()), images.overlay(map.getImagePath()));
                }).toList();
        pdf.figures("5. Visual evidence", "Warmer colours mark image regions that contributed most to the model’s "
                + "decision. They show where the model looked, not proof of manipulation.", figures);
    }

    private void methodology(PdfLayout pdf, boolean photo, Map<String, Object> metrics) {
        String head = display(metrics.get("binaryHeadSource"));
        boolean trained = photo || "dfdc-trained".equals(head);
        var paragraphs = new ArrayList<String>();
        paragraphs.add(trained
                ? "DeepShield uses MTCNN to locate faces and an EfficientNet-B7 classifier using weights trained "
                        + "on the Deepfake Detection Challenge (DFDC) video dataset."
                : "DeepShield uses MTCNN to locate faces and an EfficientNet-B7 backbone.");
        if ("untrained".equals(head)) {
            paragraphs.add(UNTRAINED_WARNING);
        } else if (!trained) {
            paragraphs.add("The classifier head used for this analysis was not recorded.");
        }
        if (photo) {
            paragraphs.add("The classifier scores each face crop as a single image. The highest face score is "
                    + "compared with the configured decision threshold to assign the photo verdict.");
        } else {
            paragraphs.add("The video pipeline samples the video and scores one face crop per eligible sampled frame. "
                    + (trained ? "It averages the face logits before computing class probabilities. " : "")
                    + "The highest-scoring crops are selected for review.");
            if (trained && Boolean.TRUE.equals(metrics.get("headsUntrained"))) {
                paragraphs.add("The attribution and temporal heads of the network are untrained and are not used to produce the verdict.");
            }
        }
        paragraphs.add("Results are probabilistic. The detector can miss fully AI-generated faces, manipulations unlike its "
                + "training data, or manipulation obscured by heavy compression, small faces, or partly hidden faces. "
                + "The classifier evaluates face crops and is unsuitable for non-face content. "
                + "A REAL result is not proof of authenticity. Heatmaps explain the model’s decision and do not prove manipulation.");
        pdf.sectionText("6. Methodology and limitations", paragraphs.toArray(String[]::new));
    }

    private void custody(PdfLayout pdf, UUID caseId, UUID reportId) {
        var events = audit.findByResourceIdInAndActionInOrderByCreatedAtAscIdAsc(
                List.of(caseId.toString(), reportId.toString()), AUDIT_ACTIONS, PageRequest.of(0, AUDIT_LIMIT + 1));
        if (events.isEmpty()) {
            pdf.sectionText("7. Chain of custody", "No matching audit events were recorded.");
            return;
        }
        var rows = events.stream().limit(AUDIT_LIMIT).map(event -> new String[] {
                time(event.getCreatedAt()), display(event.getAction()), person(event.getUser(), true, false),
                ipAddress(event.getIpAddress())}).toList();
        pdf.grid("7. Chain of custody", new String[] {"Time", "Action", "User / role", "IP address"},
                new float[] {1.55f, 1.25f, 1.6f, 1}, rows);
        if (events.size() > AUDIT_LIMIT) pdf.text("Audit history truncated after the first 50 matching events.");
        pdf.text("Audit history as recorded when this copy was generated.");
    }

    private void appendix(PdfLayout pdf, Map<String, Object> metrics) {
        if (metrics.isEmpty()) {
            pdf.sectionText("8. Appendix · Technical parameters", "Technical parameters were not recorded for this analysis");
            return;
        }
        var rows = new ArrayList<Row>();
        int skipped = 0;
        for (var entry : new TreeMap<>(metrics).entrySet()) {
            if (DISPLAYED_METRICS.contains(entry.getKey())) continue;
            String key = PARAMETER_NAMES.getOrDefault(entry.getKey(), entry.getKey());
            skipped += appendParameter(rows, key, entry.getValue());
        }
        String heading = "8. Appendix · Technical parameters";
        if (rows.isEmpty()) pdf.sectionText(heading, "No additional technical parameters.");
        else pdf.data(heading, "Parameter", rows);
        if (skipped > 0) pdf.text("Large entries omitted: " + skipped + ".");
    }

    private static int appendParameter(List<Row> rows, String key, Object value) {
        if (value instanceof Map<?, ?> map && !map.isEmpty()) {
            if (map.size() > 20) return 1;
            int skipped = 0;
            for (var entry : map.entrySet()) {
                String subkey = entry.getKey().toString();
                skipped += appendParameter(rows, key + "." + PARAMETER_NAMES.getOrDefault(subkey, subkey), entry.getValue());
            }
            return skipped;
        }
        if (value instanceof List<?> list && list.stream().anyMatch(item -> item instanceof Map<?, ?> || item instanceof List<?>)) {
            if (list.size() > 20) return 1;
            int skipped = 0;
            for (int index = 0; index < list.size(); index++) {
                skipped += appendParameter(rows, key + "." + (index + 1), list.get(index));
            }
            return skipped;
        }
        if (value instanceof List<?> list && list.size() > 20) return 1;
        String rendered = parameterValue(value);
        if (rendered.length() > 600) return 1;
        rows.add(new Row(key, rendered));
        return 0;
    }

    private static String parameterValue(Object value) {
        if (value instanceof Number number && Double.isFinite(number.doubleValue())) {
            return new BigDecimal(number.toString()).setScale(4, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
        }
        if (value instanceof Boolean flag) return flag ? "Yes" : "No";
        if (value instanceof List<?> list && !list.isEmpty()) {
            return list.stream().map(PdfReportService::parameterValue).collect(java.util.stream.Collectors.joining(", "));
        }
        if (value instanceof Collection<?> || value instanceof Map<?, ?>) return MISSING;
        return display(value);
    }

    private void integrity(PdfLayout pdf, AnalysisResult analysis, Instant generatedAt) {
        pdf.data("9. Integrity and review", "Integrity field", List.of(
                new Row("Report ID", display(analysis.getId()), true),
                new Row("Case ID", display(analysis.getVideo().getId()), true),
                new Row("Evidence SHA-256", display(analysis.getVideo().getFileHash()), true),
                new Row("Generated at", time(generatedAt)),
                new Row("Format version", FORMAT_VERSION)));
        pdf.text("The SHA-256 of this PDF is returned by the download service in the X-Report-SHA256 header "
                + "and stored with the report record.");
        pdf.data(null, "Examiner review", List.of(
                new Row("Examiner name", "________________________________________________"),
                new Row("Signature", "________________________________________________"),
                new Row("Date", "________________________________________________"),
                new Row("Notes", "________________________________________________\n\n________________________________________________")));
    }

    private static String ipAddress(String address) {
        return switch (display(address)) {
            case "::1", "0:0:0:0:0:0:0:1" -> "::1 (local)";
            case "127.0.0.1" -> "127.0.0.1 (local)";
            default -> display(address);
        };
    }

    private static String label(boolean photo, int number) {
        return photo ? "Face " + (number + 1L) : "Frame " + number;
    }

    private static String person(User user, boolean role, boolean organisation) {
        if (user == null) return MISSING;
        var parts = new ArrayList<String>();
        parts.add(display(user.getName()));
        if (role) parts.add(display(user.getRole() == null ? null : user.getRole().getName()));
        if (organisation) parts.add(display(user.getOrganization()));
        return String.join(" · ", parts);
    }

    private static String display(Object value) {
        if (value == null || (value instanceof String text && text.isBlank())) return MISSING;
        return value.toString().replaceAll("[\\p{Cc}\\p{Cf}]", " ");
    }

    private static String time(Instant instant) {
        return instant == null ? MISSING : UTC.format(instant);
    }

    private static String size(long bytes) {
        if (bytes < 0) return MISSING;
        if (bytes < 1024) return bytes + " bytes";
        double amount = bytes;
        int unit = 0;
        String[] units = {"bytes", "KiB", "MiB", "GiB", "TiB", "PiB", "EiB"};
        while (amount >= 1024 && unit < units.length - 1) {
            amount /= 1024;
            unit++;
        }
        return String.format(Locale.ROOT, "%.1f %s (%,d bytes)", amount, units[unit], bytes);
    }

    private static String mediaProperty(Double saved, Object inferred, String unit) {
        Number value = positive(saved);
        if (value == null) value = positive(inferred);
        return value == null ? MISSING : parameterValue(value) + unit;
    }

    private static Number positive(Object value) {
        if (value instanceof Number number && Double.isFinite(number.doubleValue())
                && number.doubleValue() > 0) return number;
        return null;
    }

    private static Double score(Object value) {
        if (!(value instanceof Number number)) return null;
        double score = number.doubleValue();
        return Double.isFinite(score) && score >= 0 && score <= 1 ? score : null;
    }

    private static String percent(Object value) {
        Double score = score(value);
        return score == null ? MISSING : String.format(Locale.ROOT, "%.1f%%", score * 100);
    }

    private static String decimal(Double value, String unit) {
        return value == null || !Double.isFinite(value) ? MISSING : String.format(Locale.ROOT, "%.1f%s", value, unit);
    }
}
