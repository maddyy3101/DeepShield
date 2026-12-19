package com.deepshield.report;

import com.deepshield.dto.ApiDtos.AnalysisResponse;
import com.deepshield.entity.AnalysisResult;
import com.deepshield.entity.User;
import com.deepshield.entity.Video.MediaType;
import com.deepshield.service.*;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import lombok.*;
import org.springframework.stereotype.Service;
import java.io.*;
import java.time.Instant;
import com.deepshield.exception.Exceptions.StorageException;
import java.util.*;

@Service
@RequiredArgsConstructor
public class PdfReportService {
    private final AnalysisService analysis;
    private final VideoService videos;

    public byte[] generate(AnalysisResult result, User requester, Instant generatedAt) {
        UUID id = result.getId();
        AnalysisResponse a = analysis.get(id);
        var v = videos.get(a.videoId());
        try (var out = new ByteArrayOutputStream()) {
            var d = new Document();
            PdfWriter.getInstance(d, out);
            d.open();
            d.add(new Paragraph("DEEPSHIELD", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20)));
            d.add(new Paragraph("AI/ML-Based Face-Swap Deepfake Investigation Report\n\n"));
            d.add(new Paragraph((v.getMediaType() == MediaType.IMAGE ? "Photo: " : "Video: ") + v.getOriginalFileName()));
            d.add(new Paragraph("SHA-256: " + v.getFileHash()));
            d.add(new Paragraph("Verdict: " + a.prediction() + " | Confidence: " + a.confidence() + "%"));
            boolean photo = v.getMediaType() == MediaType.IMAGE;
            d.add(new Paragraph("Analysis time: " + a.processingTime() + " ms\n\n"
                    + (photo ? "Artifact breakdown" : "Artifacts")));
            var t = new PdfPTable(3);
            for (String h : java.util.List.of("Type", photo ? "Signal" : "Detected", "Remarks"))
                t.addCell(h);
            for (var x : a.artifacts()) {
                t.addCell(photo ? switch (x.type()) {
                    case "LIGHTING" -> "Lighting";
                    case "FACE_BLENDING" -> "Face-edge contrast";
                    case "FREQUENCY" -> "High-frequency detail";
                    default -> x.type();
                } : x.type());
                String value = Boolean.toString(x.detected());
                if (photo) {
                    value = x.confidence() == null ? "Unavailable"
                            : String.format(Locale.ROOT, "%.0f%%", x.confidence() * 100);
                }
                t.addCell(value);
                t.addCell(x.remarks() == null ? "" : x.remarks());
            }
            d.add(t);
            d.add(new Paragraph("\nDigital Signature: __________________________"));
            d.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new StorageException("Could not generate PDF report", e);
        }
    }
}
