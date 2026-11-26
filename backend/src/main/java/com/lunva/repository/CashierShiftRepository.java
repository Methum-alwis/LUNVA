package com.lunva.repository;

import com.lunva.entity.CashierShift;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CashierShiftRepository extends JpaRepository<CashierShift, Long> {
    Optional<CashierShift> findFirstByCashierIdAndStatusOrderByOpenedAtDesc(Long cashierId, String status);
    List<CashierShift> findByCashierIdOrderByOpenedAtDesc(Long cashierId);
    List<CashierShift> findByStatusOrderByOpenedAtDesc(String status);
    List<CashierShift> findAllByOrderByOpenedAtDesc();
}
