package com.nvs.ams.infra.repositories;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.nvs.ams.domain.models.Unit;

public interface UnitRepository extends JpaRepository<Unit, String> {
    List<Unit> findAllByOrderByIdAsc();

    boolean existsByIdIgnoreCase(String id);
}
