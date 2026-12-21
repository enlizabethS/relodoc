package com.relodoc.cases;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RelocationCaseRepository extends JpaRepository<RelocationCase, UUID> {
    long countByOwnerId(UUID owner);

    Page<RelocationCase> findByOwnerIdAndStatus(UUID ownerId, CaseStatus status, Pageable pageable);

    @EntityGraph(attributePaths = "items")
    Optional<RelocationCase> findByIdAndOwnerId(UUID id, UUID ownerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from RelocationCase c where c.id = :id and c.owner.id = :ownerId")
    Optional<RelocationCase> findOwnedForUpdate(
            @Param("id") UUID id, @Param("ownerId") UUID ownerId);

    List<RelocationCase> findByOwnerIdAndStatus(UUID ownerId, CaseStatus status);
}
