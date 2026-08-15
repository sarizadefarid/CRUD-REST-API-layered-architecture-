package com.example.week1.service;

import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class FileStorageService {

    @Value("${app.file.upload-dir:uploads}")
    private String uploadDir;

    @Value("${app.file.max-size-bytes:5242880}")
    private long maxSizeBytes;

    @Value("${app.file.allowed-content-types:image/jpeg,image/png,image/gif,application/pdf}")
    private String allowedContentTypesRaw;

    private Path storageLocation;
    private List<String> allowedContentTypes;

    @PostConstruct
    public void init() {
        this.storageLocation = Paths.get(uploadDir).toAbsolutePath().normalize();
        this.allowedContentTypes = Arrays.asList(allowedContentTypesRaw.split(","));
        try {
            Files.createDirectories(storageLocation);
        } catch (IOException e) {
            throw new RuntimeException("Could not create upload directory: " + storageLocation, e);
        }
    }

    public String store(MultipartFile file) {
        validate(file);

        String originalFileName = StringUtils.cleanPath(
                file.getOriginalFilename() != null ? file.getOriginalFilename() : "file");
        String extension = "";
        int dotIndex = originalFileName.lastIndexOf('.');
        if (dotIndex >= 0) {
            extension = originalFileName.substring(dotIndex);
        }

        String storedFileName = UUID.randomUUID() + extension;

        try {
            if (storedFileName.contains("..")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid file name");
            }
            Path targetLocation = this.storageLocation.resolve(storedFileName);
            Files.copy(file.getInputStream(), targetLocation);
            return storedFileName;
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Failed to store file " + originalFileName, e);
        }
    }

    public Resource loadAsResource(String fileName) {
        String cleanFileName = StringUtils.cleanPath(fileName);
        if (cleanFileName.contains("..")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid file name");
        }
        try {
            Path filePath = this.storageLocation.resolve(cleanFileName).normalize();
            Resource resource = new UrlResource(filePath.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found: " + fileName);
            }
            return resource;
        } catch (MalformedURLException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found: " + fileName, e);
        }
    }

    private void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot upload an empty file");
        }

        if (file.getSize() > maxSizeBytes) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    String.format("File size %d bytes exceeds the maximum allowed size of %d bytes",
                            file.getSize(), maxSizeBytes));
        }

        String contentType = file.getContentType();
        if (contentType == null || !allowedContentTypes.contains(contentType)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Unsupported file type: " + contentType + ". Allowed types: " + allowedContentTypesRaw);
        }
    }

    /**
     * Deletes stored files whose last-modified time is older than the given retention
     * period. Used by the scheduled daily cleanup job. Returns the number of files deleted.
     */
    public int deleteFilesOlderThan(int retentionDays) {
        Instant cutoff = Instant.now().minus(retentionDays, ChronoUnit.DAYS);
        int deletedCount = 0;

        try (var files = Files.list(storageLocation)) {
            List<Path> candidates = files.filter(Files::isRegularFile).collect(Collectors.toList());
            for (Path path : candidates) {
                FileTime lastModified = Files.getLastModifiedTime(path);
                if (lastModified.toInstant().isBefore(cutoff)) {
                    try {
                        Files.deleteIfExists(path);
                        deletedCount++;
                    } catch (IOException e) {
                        // Skip files that can't be deleted (e.g. in-use) and continue the sweep.
                    }
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to scan upload directory for cleanup: " + storageLocation, e);
        }

        return deletedCount;
    }
}