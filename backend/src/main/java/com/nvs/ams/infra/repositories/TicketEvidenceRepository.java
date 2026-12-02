package com.nvs.ams.infra.repositories;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.nvs.ams.domain.models.TicketEvidence;

public interface TicketEvidenceRepository extends JpaRepository<TicketEvidence, Long> {
    List<TicketEvidence> findByTicketIdInOrderByCreatedAtAscIdAsc(Collection<Long> ticketIds);

    boolean existsByTicketIdAndCreatedAtGreaterThanEqual(Long ticketId, Instant createdAt);
}
