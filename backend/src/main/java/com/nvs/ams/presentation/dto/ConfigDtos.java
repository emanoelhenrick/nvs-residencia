package com.nvs.ams.presentation.dto;

import java.util.List;

/** Corpos de /config/* (leitura e alteração usam o mesmo formato). */
public final class ConfigDtos {

    private ConfigDtos() {
    }

    /** Uma célula da matriz: severidade (S1-S4) x urgência (HIGH/MEDIUM/LOW) -> prioridade (P1-P4). */
    public record MatrixCell(String severity, String urgency, String priority) {}

    public record PriorityMatrix(List<MatrixCell> cells, String updatedAt, String updatedBy) {}

    /** Prazos em minutos. "coverage" é informativo (a janela de cobertura é fixa no código). */
    public record SlaPolicyItem(String priority, Integer tmrMinutes, Integer tmsMinutes, String coverage) {}

    public record SlaPolicies(List<SlaPolicyItem> policies, String updatedAt, String updatedBy) {}

    public record Outbreak(Integer minTickets, Integer windowMinutes, String updatedAt, String updatedBy) {}
}
