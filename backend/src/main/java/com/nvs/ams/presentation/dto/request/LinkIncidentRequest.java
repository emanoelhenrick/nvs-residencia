package com.nvs.ams.presentation.dto.request;

import java.util.List;

public record LinkIncidentRequest(List<String> childIds, String parentId, String justification) {
}
