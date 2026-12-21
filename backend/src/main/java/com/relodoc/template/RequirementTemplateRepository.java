package com.relodoc.template;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface RequirementTemplateRepository extends JpaRepository<RequirementTemplate, UUID> {
    Page<RequirementTemplate> findByPublishedTrueAndArchivedAtIsNull(Pageable pageable);

    Page<RequirementTemplate> findByCountryCodeAndPublishedTrueAndArchivedAtIsNull(
            String countryCode, Pageable pageable);

    @EntityGraph(attributePaths = "items")
    Optional<RequirementTemplate> findByIdAndPublishedTrueAndArchivedAtIsNull(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from RequirementTemplate t where t.id = :id")
    Optional<RequirementTemplate> findByIdForUpdate(@Param("id") UUID id);
}
