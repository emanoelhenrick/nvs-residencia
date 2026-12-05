package com.nvs.ams.services;

/** Filtros aceitos em GET /tickets (todos opcionais). Datas no formato yyyy-MM-dd. */
public record TicketQuery(
        String search,
        String unitId,
        String status,
        String priority,
        String assignee,
        String category,
        String from,
        String to,
        String kind,
        String parentId
) {
}
