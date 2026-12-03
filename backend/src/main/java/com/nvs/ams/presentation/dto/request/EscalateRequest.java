package com.nvs.ams.presentation.dto.request;

/**
 * Escalonamento. "text" é a justificativa (o frontend atual envia só ela).
 * Com "assigneeId" (código do usuário) o chamado passa para essa pessoa e a equipe dela;
 * com só "teamId" vai para a fila da equipe. Sem nenhum dos dois, apenas registra a revisão.
 */
public record EscalateRequest(String text, Long teamId, String assigneeId) {
}
