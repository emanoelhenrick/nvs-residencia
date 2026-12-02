package com.nvs.ams.presentation.dto.request;

public record TriageRequest(
        String severity,
        String urgency,
        String scope,
        String assigneeId,
        String justification
) {}
