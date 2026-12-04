package com.nvs.ams.domain.models.enums;

public enum TicketKind {
    CHAMADO("chamado"),
    INCIDENTE_PAI("incidente-pai");

    private final String token;

    TicketKind(String token) {
        this.token = token;
    }

    public String token() {
        return token;
    }
}
