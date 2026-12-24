package com.finora.category;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CategoryRepository extends JpaRepository<Category, UUID> {

    List<Category> findByUserIdAndArchivedFalseOrderByTypeAscNameAsc(UUID userId);

    List<Category> findByUserIdOrderByArchivedAscTypeAscNameAsc(UUID userId);

    List<Category> findByUserIdAndTypeAndArchivedFalseOrderByNameAsc(UUID userId, CategoryType type);

    List<Category> findByUserIdAndTypeOrderByArchivedAscNameAsc(UUID userId, CategoryType type);

    Optional<Category> findByIdAndUserId(UUID id, UUID userId);

    boolean existsByUserIdAndTypeAndNameIgnoreCaseAndArchivedFalse(UUID userId, CategoryType type, String name);

    @Query(value = "SELECT EXISTS(SELECT 1 FROM transactions WHERE category_id = :categoryId)", nativeQuery = true)
    boolean hasAnyTransactions(UUID categoryId);
}
