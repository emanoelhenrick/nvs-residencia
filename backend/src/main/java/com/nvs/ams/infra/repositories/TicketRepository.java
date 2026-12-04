package com.nvs.ams.infra.repositories;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.nvs.ams.domain.models.Ticket;
import com.nvs.ams.domain.models.enums.TicketKind;
import com.nvs.ams.domain.models.enums.TicketStatus;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    // Número da sequence que gera o protocolo
    @Query (value = "SELECT nextval('ticket_protocol_seq')", nativeQuery = true)
    long nextProtocolNumber();

    Optional<Ticket> findByProtocol(String protocol);

    List<Ticket> findByProtocolIn(Collection<String> protocols);

    List<Ticket> findByParentIdIn(Collection<Long> parentIds);

    List<Ticket> findByOpenedAtGreaterThanEqualAndOpenedAtLessThan(Instant from, Instant to);

    /** Usado pelo job de SLA: só chamados que ainda podem gerar alerta, violação ou fechamento. */
    List<Ticket> findByKindAndStatusIn(TicketKind kind, Collection<TicketStatus> statuses);

    /** Candidatos a surto: mesma categoria e unidade, abertos dentro da janela. */
    List<Ticket> findByCategoryIdAndUnitIdAndKindAndOpenedAtBetween(
            Long categoryId, String unitId, TicketKind kind, Instant from, Instant to);

    /** Fila de triagem (ordenada no serviço por prioridade e espera). */
    List<Ticket> findByKindAndStatusInOrderByOpenedAtAsc(TicketKind kind, Collection<TicketStatus> statuses);

    boolean existsByUnitId(String unitId);

    boolean existsByRequesterId(Long userId);

    boolean existsByAssigneeId(Long userId);

    boolean existsBySupplierUserId(Long userId);
}
