package io.picstr.app.service;

import java.io.IOException;
import java.time.LocalDateTime;

import com.drew.imaging.ImageProcessingException;
import io.picstr.app.model.ProcessingStatus;
import io.picstr.app.repository.PhotoRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

/**
 * Fills in the file hash, capture time and metadata (FR-UPL-14/15) of photos stored before these were recorded,
 * once at startup. It reads the stored original, which for converted HEIC photos is the JPEG, so their hash won't
 * match a re-upload of the HEIC file. Idempotent: only photos without a hash are touched; failures are logged and
 * retried on the next start.
 */
@Slf4j
@Service
public class PhotoMetadataBackfill {

    private final PhotoRepository photoRepository;
    private final StorageService storageService;

    public PhotoMetadataBackfill(PhotoRepository photoRepository, StorageService storageService) {
        this.photoRepository = photoRepository;
        this.storageService = storageService;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        var backfilled = backfill();
        if (backfilled > 0) {
            log.info("Backfilled hash and metadata of {} photos", backfilled);
        }
    }

    int backfill() {
        int backfilled = 0;
        // Photos still processing are skipped: the HEIC conversion may replace their original meanwhile.
        for (var photo : photoRepository.findBySha256IsNullAndProcessingStatusNot(ProcessingStatus.PROCESSING)) {
            var key = photo.getInternalFilename();
            try {
                var original = storageService.get(key);
                if (original.isEmpty()) {
                    log.warn("Original {} of photo {} not found, so its hash and metadata can't be backfilled",
                            key, photo.getId());
                    continue;
                }
                byte[] bytes;
                try (var content = original.get().content()) {
                    bytes = content.readAllBytes();
                }
                LocalDateTime takenAt = null;
                String metadataJson = null;
                try {
                    var metadata = ImageMetadata.read(bytes);
                    takenAt = metadata.takenAt();
                    metadataJson = metadata.json();
                } catch (ImageProcessingException | IOException e) {
                    // The hash is still worth recording
                    log.warn("Could not read metadata of photo {}: {}", photo.getId(), e.getMessage());
                }
                backfilled += photoRepository.backfillFileMetadata(photo.getId(), PhotoService.sha256(bytes),
                        takenAt, metadataJson);
            } catch (RuntimeException | IOException e) {
                log.error("Failed to backfill hash and metadata of photo {}", photo.getId(), e);
            }
        }
        return backfilled;
    }
}
