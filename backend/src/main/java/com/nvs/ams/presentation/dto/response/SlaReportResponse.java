package com.nvs.ams.presentation.dto.response;

import java.time.LocalDate;
import java.util.List;

public record SlaReportResponse(
        LocalDate from,
        LocalDate to,
        List<DimensionMetrics> byPriority,
        List<DimensionMetrics> byTeam
) {
    /**
     * Cumprimento e violações de TMR/TMS. Os tempos médios (em minutos de cobertura, descontadas
     * as pausas) consideram só os chamados com primeira resposta (TMR) ou resolvidos (TMS).
     */
    public record DimensionMetrics(
            String dimension,
            String value,
            long ticketCount,
            long tmrMeasuredCount,
            long tmrCompliantCount,
            long tmrViolationCount,
            double tmrCompliancePercent,
            long tmsMeasuredCount,
            long tmsCompliantCount,
            long tmsViolationCount,
            double tmsCompliancePercent,
            Double avgTmrMinutes,
            Double avgTmsMinutes
    ) {
    }

    /** GET /metrics/sla: filtros aplicados, total geral e quebras por prioridade e equipe. */
    public record Metrics(
            LocalDate from,
            LocalDate to,
            String priority,
            String team,
            DimensionMetrics overall,
            List<DimensionMetrics> byPriority,
            List<DimensionMetrics> byTeam
    ) {
    }
}
