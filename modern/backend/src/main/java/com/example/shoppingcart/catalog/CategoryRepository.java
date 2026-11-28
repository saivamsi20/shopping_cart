package com.example.shoppingcart.catalog;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<CategoryEntity, UUID> {
  List<CategoryEntity> findAllByActiveTrueOrderByNameAsc();

  List<CategoryEntity> findAllByOrderByNameAsc();

  boolean existsBySlug(String slug);

  boolean existsBySlugAndIdNot(String slug, UUID id);

  boolean existsByParent_IdAndActiveTrue(UUID parentId);
}
