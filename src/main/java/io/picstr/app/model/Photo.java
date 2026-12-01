package io.picstr.app.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.Getter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "photos")
public class Photo {

    /** Maximum number of tags per photo. */
    public static final int MAX_TAGS = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String originalFilename;

    @Column(nullable = false, length = 255)
    private String internalFilename;

    @Column(nullable = false, length = 100)
    private String contentType;

    @Column(nullable = false)
    private long sizeBytes;

    /** SHA-256 (hex) of the file as uploaded; null for photos stored before it was recorded. */
    @Column(length = 64)
    private String sha256;

    @Column(length = 1000)
    private String description;

    @Column(precision = 10, scale = 7)
    private BigDecimal latitude;

    @Column(precision = 10, scale = 7)
    private BigDecimal longitude;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
            name = "photo_tags",
            joinColumns = @JoinColumn(name = "photo_id"),
            inverseJoinColumns = @JoinColumn(name = "tag_id")
    )
    private Set<Tag> tags = new LinkedHashSet<>();

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(nullable = false)
    private Instant uploadedAt;

    /** EXIF DateTimeOriginal as the camera's local time (EXIF stores no time zone); null if unknown. */
    @Column(name = "taken_at")
    private LocalDateTime takenAt;

    /** All metadata of the uploaded file as JSON: {"directory": {"tag": "description"}}; null if unknown. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadata_json")
    private String metadataJson;

    @Column(name = "delete_date")
    private Instant deleteDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "processing_status", nullable = false, length = 20)
    private ProcessingStatus processingStatus = ProcessingStatus.READY;

    @PrePersist
    void onPrePersist() {
        if (uploadedAt == null) {
            uploadedAt = Instant.now();
        }
    }

    @Transient
    public boolean isProcessing() {
        return processingStatus == ProcessingStatus.PROCESSING;
    }

    @Transient
    public boolean isProcessingFailed() {
        return processingStatus == ProcessingStatus.FAILED;
    }

    @Transient
    public String getThumbnailKey() {
        return ThumbnailKeys.forOriginal(internalFilename);
    }

    public String getTagSummary() {
        if (tags == null || tags.isEmpty()) {
            return "-";
        }
        return tags.stream()
                .map(Tag::getName)
                .sorted()
                .collect(Collectors.joining(", "));
    }
}
