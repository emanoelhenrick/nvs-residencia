package com.nvs.ams.domain.models.enums;

public enum Severity {
    S1, S2, S3, S4;

    /** A prioridade nasce da severidade: S2 -> P2. */
    public TicketPriority defaultPriority() {
        return TicketPriority.valueOf("P" + name().substring(1));
    }
}
