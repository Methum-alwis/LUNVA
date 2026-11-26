package com.lunva.repository;

import com.lunva.entity.StoreBanner;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StoreBannerRepository extends JpaRepository<StoreBanner, Long> {
    Optional<StoreBanner> findBySlotKeyIgnoreCase(String slotKey);
    List<StoreBanner> findAllByOrderByDisplayOrderAscIdAsc();
}
