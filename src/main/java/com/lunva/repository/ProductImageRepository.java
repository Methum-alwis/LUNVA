package com.lunva.repository;

import com.lunva.entity.ProductImage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductImageRepository extends JpaRepository<ProductImage, Long> {

    @Query("SELECT pi FROM ProductImage pi LEFT JOIN FETCH pi.variant LEFT JOIN FETCH pi.event WHERE pi.event.id = :eventId ORDER BY pi.isPrimary DESC, pi.displayOrder ASC, pi.id ASC")
    List<ProductImage> findByEventIdOrdered(@Param("eventId") Long eventId);

    @Query("SELECT pi FROM ProductImage pi LEFT JOIN FETCH pi.variant LEFT JOIN FETCH pi.event ORDER BY pi.event.id ASC, pi.isPrimary DESC, pi.displayOrder ASC, pi.id ASC")
    List<ProductImage> findAllWithRelationsOrdered();

    @Query("SELECT pi FROM ProductImage pi LEFT JOIN FETCH pi.event WHERE pi.normalizedUrl = :normalizedUrl AND pi.event.id <> :eventId")
    List<ProductImage> findCrossProductDuplicates(@Param("normalizedUrl") String normalizedUrl, @Param("eventId") Long eventId);

    @Query("SELECT pi FROM ProductImage pi LEFT JOIN FETCH pi.event WHERE pi.fileHash = :fileHash AND pi.fileHash IS NOT NULL AND pi.event.id <> :eventId")
    List<ProductImage> findCrossProductHashDuplicates(@Param("fileHash") String fileHash, @Param("eventId") Long eventId);

    List<ProductImage> findByVariantIdOrderByDisplayOrderAscIdAsc(Long variantId);

    void deleteByVariantId(Long variantId);

    void deleteByEventId(Long eventId);
}
