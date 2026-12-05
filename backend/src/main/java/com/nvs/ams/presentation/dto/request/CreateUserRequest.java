package com.nvs.ams.presentation.dto.request;

public record CreateUserRequest(String name, String email, String role, String unitId, String supplier) {
}
