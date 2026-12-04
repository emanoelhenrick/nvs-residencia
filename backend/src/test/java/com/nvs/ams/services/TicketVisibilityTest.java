package com.nvs.ams.services;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.nvs.ams.domain.models.Ticket;
import com.nvs.ams.domain.models.Unit;
import com.nvs.ams.domain.models.User;
import com.nvs.ams.domain.models.enums.TicketKind;
import com.nvs.ams.domain.models.enums.UserRole;

class TicketVisibilityTest {

    private Unit unit(String id) {
        Unit unit = new Unit();
        unit.setId(id);
        return unit;
    }

    private User user(long id, UserRole role, Unit unit) {
        User user = new User();
        user.setId(id);
        user.setRole(role);
        user.setUnit(unit);
        return user;
    }

    private Ticket ticket(Unit unit, TicketKind kind) {
        Ticket ticket = new Ticket();
        ticket.setUnit(unit);
        ticket.setKind(kind);
        return ticket;
    }

    @Test
    void requesterSeesOnlyTicketsOfOwnUnit() {
        Unit own = unit("Loja 042");
        User requester = user(1, UserRole.REQUESTER, own);
        assertTrue(TicketService.visibleTo(requester, ticket(own, TicketKind.CHAMADO)));
        assertFalse(TicketService.visibleTo(requester, ticket(unit("Loja 015"), TicketKind.CHAMADO)));
    }

    @Test
    void requesterNeverSeesParentIncidents() {
        Unit own = unit("Loja 042");
        User requester = user(1, UserRole.REQUESTER, own);
        assertFalse(TicketService.visibleTo(requester, ticket(own, TicketKind.INCIDENTE_PAI)));
    }

    @Test
    void supplierSeesOnlyAssignedTickets() {
        Unit unit = unit("Loja 042");
        User supplier = user(7, UserRole.SUPPLIER, null);
        Ticket assigned = ticket(unit, TicketKind.CHAMADO);
        assigned.setSupplierUser(supplier);
        assertTrue(TicketService.visibleTo(supplier, assigned));
        assertFalse(TicketService.visibleTo(supplier, ticket(unit, TicketKind.CHAMADO)));
    }

    @Test
    void staffSeesEverything() {
        User leader = user(9, UserRole.LEADER, null);
        assertTrue(TicketService.visibleTo(leader, ticket(unit("CD 001"), TicketKind.INCIDENTE_PAI)));
    }
}
