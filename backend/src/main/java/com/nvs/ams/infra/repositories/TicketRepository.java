package com.nvs.ams.infra.repositories;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.nvs.ams.domain.models.Ticket;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    // Número da sequence que gera o protocolo
    @Query (value = "SELECT nextval('ticket_protocol_seq')", nativeQuery = true)
    long nextProtocolNumber();

    Optional<Ticket> findByProtocol(String protocol);

    List<Ticket> findByProtocolIn(Collection<String> protocols);

    List<Ticket> findByParentIdIn(Collection<Long> parentIds);

    List<Ticket> findByOpenedAtGreaterThanEqualAndOpenedAtLessThan(Instant from, Instant to);

    boolean existsByUnitId(String unitId);

    boolean existsByRequesterId(Long userId);

    boolean existsByAssigneeId(Long userId);

    boolean existsBySupplierUserId(Long userId);
}
