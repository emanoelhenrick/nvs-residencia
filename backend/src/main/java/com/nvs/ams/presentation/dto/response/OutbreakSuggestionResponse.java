package com.nvs.ams.presentation.dto.response;

import java.util.List;

/**
 * Resultado de GET /tickets/{id}/outbreak-suggestion. Sem surto: outbreak = false e lista vazia.
 * "ticketIds" traz os protocolos correlatos (incluindo o próprio chamado), em ordem de abertura.
 */
public record OutbreakSuggestionResponse(
        boolean outbreak,
        int minTickets,
        int windowMinutes,
        String category,
        String unitId,
        List<String> ticketIds
) {
}
