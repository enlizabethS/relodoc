package com.relodoc.workspace;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface CaseShareRepository extends JpaRepository<CaseShare, UUID> {
    Optional<CaseShare> findByTokenHash(String hash);

    List<CaseShare> findByRelocationCaseIdOrderByCreatedAtDesc(UUID id);
}
