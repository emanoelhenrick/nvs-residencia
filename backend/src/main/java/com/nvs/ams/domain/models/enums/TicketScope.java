package com.nvs.ams.domain.models.enums;

public enum TicketScope {
    THIS("este"),
    OTHERS("outros");

    private final String token;

    TicketScope(String token) {
        this.token = token;
    }

    public String token() {
        return token;
    }

    public static TicketScope fromToken(String value) {
        return "outros".equals(value) ? OTHERS : THIS;
    }
}
