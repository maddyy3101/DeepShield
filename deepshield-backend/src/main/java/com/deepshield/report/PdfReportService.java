package com.deepshield.report;

import com.deepshield.dto.ApiDtos.AnalysisResponse;
import com.deepshield.entity.Video.MediaType;
import com.deepshield.service.*;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import lombok.*;
import org.springframework.stereotype.Service;
import java.io.*;
import java.nio.file.*;
import java.util.*;

@Service
@RequiredArgsConstructor
public class PdfReportService {
    private final AnalysisService analysis;
    private final VideoService videos;
    private final StorageService storage;

    public Path generate(UUID id) {
        AnalysisResponse a = analysis.get(id);
        var v = videos.get(a.videoId());
        Path p = storage.report(id);
        try (var out = Files.newOutputStream(p)) {
            var d = new Document();
            PdfWriter.getInstance(d, out);
            d.open();
            d.add(new Paragraph("DEEPSHIELD", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20)));
            d.add(new Paragraph("AI/ML-Based Face-Swap Deepfake Investigation Report\n\n"));
            d.add(new Paragraph((v.getMediaType() == MediaType.IMAGE ? "Photo: " : "Video: ") + v.getOriginalFileName()));
            d.add(new Paragraph("SHA-256: " + v.getFileHash()));
            d.add(new Paragraph("Verdict: " + a.prediction() + " | Confidence: " + a.confidence() + "%"));
            d.add(new Paragraph("Analysis time: " + a.processingTime() + " ms\n\nArtifacts"));
            var t = new PdfPTable(3);
            for (String h : java.util.List.of("Type", "Detected", "Remarks"))
                t.addCell(h);
            for (var x : a.artifacts()) {
                t.addCell(x.type());
                t.addCell(Boolean.toString(x.detected()));
                t.addCell(x.remarks() == null ? "" : x.remarks());
            }
            d.add(t);
            d.add(new Paragraph("\nDigital Signature: __________________________"));
            d.close();
            return p;
        } catch (Exception e) {
            throw new IllegalStateException("Could not generate report", e);
        }
    }
}
