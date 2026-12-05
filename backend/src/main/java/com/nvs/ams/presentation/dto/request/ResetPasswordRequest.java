package com.nvs.ams.presentation.dto.request;

public record ResetPasswordRequest(String token, String password) {
}
