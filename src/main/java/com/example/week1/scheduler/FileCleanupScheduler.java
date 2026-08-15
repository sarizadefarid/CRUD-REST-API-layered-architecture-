package com.example.week1.scheduler;

import com.example.week1.service.FileStorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class FileCleanupScheduler {

    private static final Logger log = LoggerFactory.getLogger(FileCleanupScheduler.class);

    private final FileStorageService fileStorageService;

    @Value("${app.file.cleanup.retention-days:7}")
    private int retentionDays;

    public FileCleanupScheduler(FileStorageService fileStorageService) {
        this.fileStorageService = fileStorageService;
    }

    @Scheduled(cron = "${app.file.cleanup.cron:0 0 2 * * *}")
    public void cleanUpOldFiles() {
        log.info("Starting scheduled cleanup of files older than {} day(s)", retentionDays);
        int deletedCount = fileStorageService.deleteFilesOlderThan(retentionDays);
        log.info("Scheduled cleanup finished - deleted {} file(s)", deletedCount);
    }
}