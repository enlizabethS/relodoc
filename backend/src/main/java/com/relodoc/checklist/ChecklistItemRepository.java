package com.relodoc.checklist;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChecklistItemRepository extends JpaRepository<ChecklistItem, UUID> {
    @org.springframework.data.jpa.repository.Lock(
            jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from ChecklistItem i where i.id=:id and i.relocationCase.owner.id=:ownerId")
    Optional<ChecklistItem> findOwnedForUpdate(
            @Param("id") UUID id, @Param("ownerId") UUID ownerId);

    List<ChecklistItem> findByRelocationCaseIdOrderByPosition(UUID caseId);

    @Query(
            "select i from ChecklistItem i join fetch i.relocationCase c where i.id = :id and"
                    + " c.owner.id = :ownerId")
    Optional<ChecklistItem> findOwned(@Param("id") UUID id, @Param("ownerId") UUID ownerId);
}
