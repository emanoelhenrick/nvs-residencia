package com.nvs.ams.infra.repositories;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.nvs.ams.domain.models.TicketAction;
import com.nvs.ams.domain.models.enums.ActionKind;

public interface TicketActionRepository extends JpaRepository<TicketAction, Long> {
    List<TicketAction> findByTicketIdInOrderByCreatedAtAscIdAsc(Collection<Long> ticketIds);

    boolean existsByTicketIdAndKind(Long ticketId, ActionKind kind);
}
