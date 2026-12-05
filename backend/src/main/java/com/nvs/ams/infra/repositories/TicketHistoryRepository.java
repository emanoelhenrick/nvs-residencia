package com.nvs.ams.infra.repositories;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.nvs.ams.domain.models.TicketHistory;

public interface TicketHistoryRepository extends JpaRepository<TicketHistory, Long> {
    List<TicketHistory> findByTicketIdInOrderByCreatedAtDescIdDesc(Collection<Long> ticketIds);
}
