package com.nvs.ams.domain.models.enums;

public enum TicketStatus {
    OPEN("Aberto"),
    IN_TRIAGE("Em triagem"),
    IN_PROGRESS("Em atendimento"),
    WAITING_REQUESTER("Aguardando Solicitante"),
    WAITING_THIRD_PARTY("Aguardando Terceiro/Fornecedor"),
    RESOLVED("Resolvido"),
    CLOSED("Fechado"),
    CANCELLED("Cancelado"),
    REOPENED("Reaberto");

    private final String label;

    TicketStatus(String label) {
        this.label = label;
    }

    /** Rótulo em português usado no histórico exibido pelo frontend. */
    public String label() {
        return label;
    }

    /** Ativo = ainda em atendimento (não resolvido, fechado nem cancelado). */
    public boolean isActive() {
        return this != RESOLVED && this != CLOSED && this != CANCELLED;
    }

    public boolean isWaiting() {
        return this == WAITING_REQUESTER || this == WAITING_THIRD_PARTY;
    }
}
