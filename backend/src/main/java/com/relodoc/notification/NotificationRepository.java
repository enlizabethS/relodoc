package com.relodoc.notification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {
    @Query(
            "select n from Notification n where n.user.id = :userId and n.document.deletedAt is"
                    + " null and n.document.checklistItem.relocationCase.status ="
                    + " com.relodoc.cases.CaseStatus.ACTIVE")
    Page<Notification> findVisible(@Param("userId") UUID userId, Pageable pageable);

    @Query(
            "select count(n) from Notification n where n.user.id = :userId and n.readAt is null and"
                + " n.document.deletedAt is null and n.document.checklistItem.relocationCase.status"
                + " = com.relodoc.cases.CaseStatus.ACTIVE")
    long countVisibleUnread(@Param("userId") UUID userId);

    @Query(
            "select n from Notification n where n.id = :id and n.user.id = :userId and"
                + " n.document.deletedAt is null and n.document.checklistItem.relocationCase.status"
                + " = com.relodoc.cases.CaseStatus.ACTIVE")
    Optional<Notification> findVisibleOwned(@Param("id") UUID id, @Param("userId") UUID userId);

    @Modifying
    @Query(
            value =
                    "insert into notifications (id, user_id, document_id, kind, expires_on,"
                        + " created_at) values (:id, :userId, :documentId, :kind, :expiry, :now) on"
                        + " conflict (document_id, expires_on, kind) do nothing",
            nativeQuery = true)
    int insertIfAbsent(
            @Param("id") UUID id,
            @Param("userId") UUID userId,
            @Param("documentId") UUID documentId,
            @Param("kind") String kind,
            @Param("expiry") LocalDate expiry,
            @Param("now") Instant now);
}
