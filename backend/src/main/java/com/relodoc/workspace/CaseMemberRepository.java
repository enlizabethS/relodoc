package com.relodoc.workspace;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CaseMemberRepository extends JpaRepository<CaseMember, UUID> {}
