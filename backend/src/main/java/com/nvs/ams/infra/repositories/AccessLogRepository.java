package com.nvs.ams.infra.repositories;

import org.springframework.data.jpa.repository.JpaRepository;

import com.nvs.ams.domain.models.AccessLog;

public interface AccessLogRepository extends JpaRepository<AccessLog, Long> {
}
