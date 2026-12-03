package com.nvs.ams.presentation.dto.request;

public record CreateTicketRequest(
        String category,
        String title,
        String description,
        String impact,
        Boolean affectsOthers,
        String errorCode,
        String unitId,
        FileRequest evidence
) {}
