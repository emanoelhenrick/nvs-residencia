package com.nvs.ams.infra.repositories;

import org.springframework.data.jpa.repository.JpaRepository;

import com.nvs.ams.domain.models.SlaPolicy;
import com.nvs.ams.domain.models.enums.TicketPriority;

public interface SlaPolicyRepository extends JpaRepository<SlaPolicy, TicketPriority> {
}
