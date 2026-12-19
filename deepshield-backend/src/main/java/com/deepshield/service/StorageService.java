package com.deepshield.service;

import com.deepshield.exception.Exceptions.StorageException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;

@Service
public class StorageService {
    private final Path videos, reports, heatmaps;

    public StorageService(@Value("${app.storage.video-dir}") String v, @Value("${app.storage.report-dir}") String r,
            @Value("${app.storage.heatmap-dir}") String h) {
        videos = Paths.get(v).toAbsolutePath().normalize();
        reports = Paths.get(r).toAbsolutePath().normalize();
        heatmaps = Paths.get(h).toAbsolutePath().normalize();
        try {
            Files.createDirectories(videos);
            Files.createDirectories(reports);
            Files.createDirectories(heatmaps);
        } catch (IOException e) {
            throw new StorageException("Cannot initialize storage", e);
        }
    }

    public String storeVideo(MultipartFile f, String hash) {
        try {
            String ext = extension(f.getOriginalFilename());
            Path p = videos.resolve(hash + ext);
            Files.copy(f.getInputStream(), p, StandardCopyOption.REPLACE_EXISTING);
            return p.toString();
        } catch (IOException e) {
            throw new StorageException("Could not store video", e);
        }
    }

    public String hash(MultipartFile f) {
        try (var in = f.getInputStream()) {
            var d = MessageDigest.getInstance("SHA-256");
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) != -1;)
                d.update(b, 0, n);
            return HexFormat.of().formatHex(d.digest());
        } catch (IOException | NoSuchAlgorithmException e) {
            throw new StorageException("Could not hash video", e);
        }
    }

    public Path reportFile(UUID analysisId) {
        return reports.resolve("report-" + analysisId + ".pdf");
    }

    public Path report(UUID id) {
        return reports.resolve("investigation-" + id + ".pdf");
    }

    public void delete(String path) {
        try {
            Files.deleteIfExists(Paths.get(path));
        } catch (IOException e) {
            throw new StorageException("Could not delete file", e);
        }
    }

    private String extension(String n) {
        int i = n == null ? -1 : n.lastIndexOf('.');
        return i < 0 ? "" : n.substring(i);
    }
}
