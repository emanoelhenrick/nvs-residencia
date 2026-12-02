package com.nvs.ams.presentation.dto.request;

public record UpdateUserAccessRequest(String role, Boolean active, String justification) {
}
