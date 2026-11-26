package com.lunva.repository;

import com.lunva.entity.SavedPaymentMethod;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SavedPaymentMethodRepository extends JpaRepository<SavedPaymentMethod, Long> {

    List<SavedPaymentMethod> findByUserIdAndStatusOrderByIsDefaultDescCreatedAtDesc(Long userId, String status);

    Optional<SavedPaymentMethod> findByIdAndUserId(Long id, Long userId);

    Optional<SavedPaymentMethod> findByPreapprovalOrderRef(String preapprovalOrderRef);
}
