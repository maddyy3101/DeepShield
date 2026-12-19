package com.deepshield.service;

import com.deepshield.exception.Exceptions.StorageException;
import com.deepshield.exception.Exceptions.VideoNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class StorageService {
    private static final Pattern HEATMAP_PATH = Pattern.compile("/?heatmaps/([a-zA-Z0-9_-]+)/((?:face|frame)_[0-9]+)\\.png");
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

    public Path heatmap(String storedPath, boolean original) {
        var match = HEATMAP_PATH.matcher(storedPath);
        if (!match.matches()) {
            throw new VideoNotFoundException();
        }
        try {
            Path root = heatmaps.toRealPath();
            String name = match.group(2) + (original ? "_original.png" : ".png");
            Path path = root.resolve(match.group(1)).resolve(name);
            Path resolved = path.toRealPath();
            if (resolved.equals(path) && Files.isRegularFile(resolved)) {
                return resolved;
            }
        } catch (NoSuchFileException e) {
            throw new VideoNotFoundException();
        } catch (IOException e) {
            throw new StorageException("Could not read heatmap", e);
        }
        throw new VideoNotFoundException();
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
