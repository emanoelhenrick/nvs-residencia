package com.nvs.ams.presentation.dto.request;

import java.util.List;

public record DiscardIncidentRequest(List<String> childIds, String justification) {
}
