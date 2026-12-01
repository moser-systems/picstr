package io.picstr.app.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import io.picstr.app.model.Photo;
import io.picstr.app.model.ProcessingStatus;
import io.picstr.app.repository.PhotoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PhotoMetadataBackfillTest {

    @Mock
    private PhotoRepository photoRepository;

    @Mock
    private StorageService storageService;

    @InjectMocks
    private PhotoMetadataBackfill backfill;

    @Test
    void recordsHashCaptureTimeAndMetadataReadFromTheStoredOriginal() throws Exception {
        photosWithoutHash(photo(1L, "a.jpg"));
        var bytes = ImageMetadataTest.jpegWithDateTimeOriginal("2024:05:17 14:30:00");
        stored("a.jpg", bytes);
        when(photoRepository.backfillFileMetadata(eq(1L), any(), any(), any())).thenReturn(1);

        assertThat(backfill.backfill()).isEqualTo(1);

        verify(photoRepository).backfillFileMetadata(eq(1L), eq(PhotoService.sha256(bytes)),
                eq(LocalDateTime.of(2024, 5, 17, 14, 30)), argThat(json -> json.contains("Date/Time Original")));
    }

    @Test
    void recordsTheHashEvenIfTheMetadataCannotBeRead() {
        photosWithoutHash(photo(1L, "a.jpg"));
        var bytes = "not an image".getBytes();
        stored("a.jpg", bytes);
        when(photoRepository.backfillFileMetadata(eq(1L), any(), any(), any())).thenReturn(1);

        assertThat(backfill.backfill()).isEqualTo(1);

        verify(photoRepository).backfillFileMetadata(eq(1L), eq(PhotoService.sha256(bytes)), isNull(), isNull());
    }

    @Test
    void skipsMissingOriginalsAndKeepsGoingAfterAFailure() throws Exception {
        photosWithoutHash(photo(1L, "missing.jpg"), photo(2L, "broken.jpg"), photo(3L, "ok.jpg"));
        when(storageService.get("missing.jpg")).thenReturn(Optional.empty());
        when(storageService.get("broken.jpg")).thenThrow(new RuntimeException("storage down"));
        stored("ok.jpg", ImageMetadataTest.tinyJpeg());
        when(photoRepository.backfillFileMetadata(eq(3L), any(), any(), any())).thenReturn(1);

        assertThat(backfill.backfill()).isEqualTo(1);

        verify(photoRepository, never()).backfillFileMetadata(eq(1L), any(), any(), any());
        verify(photoRepository, never()).backfillFileMetadata(eq(2L), any(), any(), any());
    }

    @Test
    void doesNothingWhenEveryPhotoHasAHash() {
        photosWithoutHash();

        assertThat(backfill.backfill()).isZero();

        verify(photoRepository, never()).backfillFileMetadata(anyLong(), any(), any(), any());
    }

    private void photosWithoutHash(Photo... photos) {
        when(photoRepository.findBySha256IsNullAndProcessingStatusNot(ProcessingStatus.PROCESSING))
                .thenReturn(List.of(photos));
    }

    private void stored(String key, byte[] bytes) {
        when(storageService.get(key))
                .thenReturn(Optional.of(new StorageObject(new ByteArrayInputStream(bytes), bytes.length, "image/jpeg")));
    }

    private static Photo photo(Long id, String key) {
        var photo = new Photo();
        photo.setId(id);
        photo.setInternalFilename(key);
        return photo;
    }
}
