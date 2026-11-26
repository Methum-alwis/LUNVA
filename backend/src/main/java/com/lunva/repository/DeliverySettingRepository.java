package com.lunva.repository;

import com.lunva.entity.DeliverySetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DeliverySettingRepository extends JpaRepository<DeliverySetting, Long> {
}
