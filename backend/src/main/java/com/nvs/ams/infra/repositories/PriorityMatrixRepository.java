package com.nvs.ams.infra.repositories;

import org.springframework.data.jpa.repository.JpaRepository;

import com.nvs.ams.domain.models.PriorityMatrixCell;

public interface PriorityMatrixRepository extends JpaRepository<PriorityMatrixCell, Long> {
}
