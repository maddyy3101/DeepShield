package com.deepshield.report;

import com.deepshield.entity.Report;
import com.deepshield.entity.User;
import com.deepshield.exception.Exceptions.StorageException;
import com.deepshield.exception.Exceptions.VideoNotFoundException;
import com.deepshield.repository.AnalysisResultRepository;
import com.deepshield.repository.ReportRepository;
import com.deepshield.service.AnalysisService;
import com.deepshield.service.StorageService;
import com.deepshield.service.VideoService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class ReportService {
    private final ReportRepository reports;
    private final AnalysisResultRepository analyses;
    private final AnalysisService analysisService;
    private final VideoService videos;
    private final StorageService storage;
    private final PdfReportService pdf;
    private final TransactionTemplate transactions;

    public record Download(byte[] bytes, String sha256, Instant generatedAt) {}

    public Download getOrCreate(UUID analysisId, User requester) {
        try {
            return transactions.execute(status -> generateIfNeeded(analysisId, requester));
        } catch (DataIntegrityViolationException conflict) {
            // Read the winning row in a new transaction, after the failed insert has rolled back.
            analysisService.getForReport(analysisId, requester);
            return reports.findByAnalysisResultId(analysisId).flatMap(this::readVerified)
                    .orElseThrow(() -> conflict);
        }
    }

    private Download generateIfNeeded(UUID analysisId, User requester) {
        // All generators take the same database lock before checking or replacing this file.
        var analysis = analyses.lockById(analysisId)
                .orElseThrow(VideoNotFoundException::new);
        videos.getOwned(analysis.getVideo().getId(), requester);
        var report = reports.findByAnalysisResultId(analysisId).orElseGet(Report::new);
        var existing = readVerified(report);
        if (existing.isPresent()) return existing.get();

        Instant generatedAt = Instant.now();
        byte[] bytes = pdf.generate(analysis, requester, generatedAt);
        String sha256 = hash(bytes);
        Path path = storage.reportFile(analysisId);
        report.setAnalysisResult(analysis);
        report.setGeneratedAt(generatedAt);
        report.setFilePath(path.toString());
        report.setSha256(sha256);
        report.setByteSize((long) bytes.length);
        reports.saveAndFlush(report);
        writeAtomically(path, bytes);
        return new Download(bytes, sha256, generatedAt);
    }

    private Optional<Download> readVerified(Report report) {
        if (report.getSha256() == null || report.getFilePath() == null) return Optional.empty();
        try {
            byte[] bytes = Files.readAllBytes(Path.of(report.getFilePath()));
            String sha256 = hash(bytes);
            if (sha256.equals(report.getSha256()) && Long.valueOf(bytes.length).equals(report.getByteSize())) {
                return Optional.of(new Download(bytes, sha256, report.getGeneratedAt()));
            }
        } catch (IOException ignored) {
            // A missing or unreadable file can be regenerated from the analysis.
        }
        return Optional.empty();
    }

    private static void writeAtomically(Path path, byte[] bytes) {
        try {
            Path temp = Files.createTempFile(path.getParent(), ".report-", ".tmp");
            try {
                Files.write(temp, bytes);
                Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException e) {
            throw new StorageException("Could not store PDF report", e);
        }
    }

    private static String hash(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }
}
