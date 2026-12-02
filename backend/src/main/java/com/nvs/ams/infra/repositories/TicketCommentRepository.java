package com.nvs.ams.infra.repositories;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.nvs.ams.domain.models.TicketComment;

public interface TicketCommentRepository extends JpaRepository<TicketComment, Long> {
    List<TicketComment> findByTicketIdInOrderByCreatedAtAscIdAsc(Collection<Long> ticketIds);

    List<TicketComment> findByTicketIdAndCreatedAtAfter(Long ticketId, Instant createdAt);

    boolean existsByAuthorUserId(Long userId);
}
