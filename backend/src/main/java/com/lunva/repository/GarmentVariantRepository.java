package com.lunva.repository;

import com.lunva.entity.GarmentVariant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GarmentVariantRepository extends JpaRepository<GarmentVariant, Long> {

    List<GarmentVariant> findByEventIdOrderByIdAsc(Long eventId);

    List<GarmentVariant> findByEventIdAndIsAvailableTrueOrderByIdAsc(Long eventId);

    Optional<GarmentVariant> findFirstByEventIdAndIsDefaultTrue(Long eventId);

    Optional<GarmentVariant> findByEventIdAndColorNameIgnoreCase(Long eventId, String colorName);

    void deleteByEventId(Long eventId);
}
