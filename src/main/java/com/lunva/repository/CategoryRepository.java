package com.lunva.repository;

import com.lunva.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CategoryRepository extends JpaRepository<Category, Long> {
    List<Category> findByIsActiveTrueOrderByDisplayOrderAsc();
    List<Category> findByParentNameIsNullAndIsActiveTrueOrderByDisplayOrderAsc();
    List<Category> findByParentNameAndIsActiveTrueOrderByDisplayOrderAsc(String parentName);
    Optional<Category> findBySlug(String slug);
    Optional<Category> findByNameIgnoreCase(String name);
}
