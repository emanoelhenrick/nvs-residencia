package com.nvs.ams.presentation.dto.request;

/**
 * PUT /tickets/{id}/priority: reavaliação da prioridade. Não aceita prioridade direta:
 * severidade (S1-S4) e urgência (HIGH/MEDIUM/LOW ou alta/média/baixa) passam pela matriz.
 */
public record PriorityRequest(String severity, String urgency, String justification) {
}
