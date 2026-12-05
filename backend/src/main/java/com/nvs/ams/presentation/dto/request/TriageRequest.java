package com.nvs.ams.presentation.dto.request;

/**
 * Triagem. "urgency" é o texto livre exibido no chamado; "urgencyLevel" (HIGH/MEDIUM/LOW,
 * opcional) cruza com a severidade na matriz. Sem nível, a matriz usa MEDIUM.
 */
public record TriageRequest(
        String severity,
        String urgency,
        String urgencyLevel,
        String scope,
        String assigneeId,
        String justification
) {}
