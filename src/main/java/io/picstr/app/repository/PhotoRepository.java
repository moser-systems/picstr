package io.picstr.app.repository;

import io.picstr.app.model.Photo;
import io.picstr.app.model.PhotoLocation;
import io.picstr.app.model.ProcessingStatus;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface PhotoRepository extends JpaRepository<Photo, Long>, JpaSpecificationExecutor<Photo> {

	List<Photo> findByDeleteDateIsNull(Sort sort);

	Page<Photo> findByDeleteDateIsNull(Pageable pageable);

	List<Photo> findByDeleteDateIsNullAndCategory_NameIgnoreCase(String categoryName, Sort sort);

	Page<Photo> findByDeleteDateIsNullAndCategory_NameIgnoreCase(String categoryName, Pageable pageable);

	List<Photo> findDistinctByDeleteDateIsNullAndTags_NameIgnoreCase(String tagName, Sort sort);

	Page<Photo> findDistinctByDeleteDateIsNullAndTags_NameIgnoreCase(String tagName, Pageable pageable);

	List<Photo> findByDeleteDateIsNotNull(Sort sort);

	Page<Photo> findByDeleteDateIsNotNull(Pageable pageable);

	List<Photo> findByDeleteDateBefore(Instant threshold);

	Optional<Photo> findByIdAndDeleteDateIsNull(Long id);

	Optional<Photo> findByIdAndDeleteDateIsNotNull(Long id);

	Optional<Photo> findByInternalFilename(String internalFilename);

	/** Active or archived photo with this file hash. */
	Optional<Photo> findFirstBySha256(String sha256);

	/** Photos stored before file hashes were recorded (see PhotoMetadataBackfill). */
	List<Photo> findBySha256IsNullAndProcessingStatusNot(ProcessingStatus processingStatus);

	/** Sets only the columns read from the file, so edits made meanwhile are kept; photos with a hash are left alone. */
	@Transactional
	@Modifying
	@Query("update Photo p set p.sha256 = :sha256, p.takenAt = :takenAt, p.metadataJson = :metadataJson"
			+ " where p.id = :id and p.sha256 is null")
	int backfillFileMetadata(@Param("id") Long id, @Param("sha256") String sha256,
			@Param("takenAt") LocalDateTime takenAt, @Param("metadataJson") String metadataJson);

	List<Photo> findByProcessingStatus(ProcessingStatus processingStatus);

	boolean existsByInternalFilenameInAndDeleteDateIsNotNull(Collection<String> internalFilenames);

	@Query("select new io.picstr.app.model.PhotoLocation(p.id, p.latitude, p.longitude, p.internalFilename, p.originalFilename)"
			+ " from Photo p where p.deleteDate is null and p.latitude is not null and p.longitude is not null"
			+ " and p.processingStatus = io.picstr.app.model.ProcessingStatus.READY")
	List<PhotoLocation> findActiveLocations();
}
