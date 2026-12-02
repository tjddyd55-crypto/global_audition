package com.audition.platform.domain.audit;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.UUID;

public interface AdminLogRepository extends JpaRepository<AdminLog, UUID>, JpaSpecificationExecutor<AdminLog> {

    List<AdminLog> findByTargetTypeAndTargetIdOrderByCreatedAtDesc(String targetType, String targetId);
}
