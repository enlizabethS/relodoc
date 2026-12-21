package com.relodoc.document;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DocumentRepository extends JpaRepository<Document, UUID> {
    @Query(
            "select d from Document d where d.id = :id and d.checklistItem.relocationCase.owner.id"
                    + " = :ownerId and d.deletedAt is null")
    Optional<Document> findOwned(@Param("id") UUID id, @Param("ownerId") UUID ownerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Document d where d.id = :id and d.deletedAt is null")
    Optional<Document> findLiveForUpdate(@Param("id") UUID id);

    @Query(
            "select d from Document d where d.checklistItem.relocationCase.owner.id = :ownerId and"
                + " d.deletedAt is null and (:caseId is null or d.checklistItem.relocationCase.id ="
                + " :caseId) and (:status is null or d.status = :status)")
    Page<Document> searchOwned(
            @Param("ownerId") UUID ownerId,
            @Param("caseId") UUID caseId,
            @Param("status") DocumentStatus status,
            Pageable pageable);

    @Query(
            "select d from Document d where d.deletedAt is null and not exists(select n from"
                + " Document n where n.checklistItem.id=d.checklistItem.id and n.deletedAt is null"
                + " and n.uploadRevision>d.uploadRevision) and d.status ="
                + " com.relodoc.document.DocumentStatus.UNDER_REVIEW and"
                + " d.checklistItem.relocationCase.status = com.relodoc.cases.CaseStatus.ACTIVE")
    Page<Document> findReviewQueue(Pageable pageable);

    List<Document> findByChecklistItemRelocationCaseIdAndDeletedAtIsNull(UUID caseId);

    @Query(
            "select d from Document d where d.deletedAt is null and not exists(select n from"
                + " Document n where n.checklistItem.id=d.checklistItem.id and n.deletedAt is null"
                + " and n.uploadRevision>d.uploadRevision) and d.expiresOn <= :through and"
                + " d.checklistItem.relocationCase.status = com.relodoc.cases.CaseStatus.ACTIVE")
    List<Document> findExpiryCandidates(@Param("through") LocalDate through);

    @Query(
            "select d from Document d where d.deletedAt is null and not exists(select n from"
                + " Document n where n.checklistItem.id=d.checklistItem.id and n.deletedAt is null"
                + " and n.uploadRevision>d.uploadRevision) and"
                + " d.status=com.relodoc.document.DocumentStatus.UNDER_REVIEW and"
                + " d.checklistItem.relocationCase.status=com.relodoc.cases.CaseStatus.ACTIVE and"
                + " ((:groupId is null and d.checklistItem.relocationCase.owner.demoGroupId is"
                + " null) or d.checklistItem.relocationCase.owner.demoGroupId=:groupId)")
    Page<Document> findScopedReviewQueue(@Param("groupId") UUID groupId, Pageable pageable);

    @Query("select count(d) from Document d where d.uploadedBy.id=:owner and d.deletedAt is null")
    long liveCount(@Param("owner") UUID owner);

    @Query(
            "select coalesce(sum(d.sizeBytes),0) from Document d where d.uploadedBy.id=:owner and"
                    + " d.deletedAt is null")
    long liveBytes(@Param("owner") UUID owner);

    Page<Document> findByChecklistItemIdAndDeletedAtIsNullOrderByUploadRevisionDesc(
            UUID itemId, Pageable pageable);

    boolean existsByChecklistItemIdAndUploadRevisionGreaterThanAndDeletedAtIsNull(
            UUID itemId, int revision);

    boolean existsByStorageKeyAndDeletedAtIsNull(String storageKey);
}
