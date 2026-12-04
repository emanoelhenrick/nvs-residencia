package com.nvs.ams.services.support;

import java.util.Set;

import org.springframework.http.HttpStatus;

import com.nvs.ams.domain.models.User;
import com.nvs.ams.domain.models.enums.UserRole;
import com.nvs.ams.presentation.exception.ApiException;

/** Validações compartilhadas. As mensagens são exibidas diretamente pelo frontend. */
public final class Rules {

    private Rules() {
    }

    /** Falha de regra de negócio/validação (422), como a API de referência do frontend. */
    public static void need(boolean condition, String message) {
        if (!condition) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, message);
        }
    }

    public static void need(boolean condition, HttpStatus status, String message) {
        if (!condition) {
            throw new ApiException(status, message);
        }
    }

    public static String text(String value) {
        return value == null ? "" : value.trim();
    }

    public static String requireText(String value, String label, int min) {
        String trimmed = text(value);
        need(trimmed.length() >= min, label + ": informe ao menos " + min + " caracteres.");
        return trimmed;
    }

    /** 403 quando o perfil do usuário não está entre os permitidos. */
    public static void allow(User user, Set<UserRole> roles) {
        need(roles.contains(user.getRole()), HttpStatus.FORBIDDEN, "Seu perfil não permite esta ação.");
    }

    public static void allow(User user, UserRole role) {
        need(user.getRole() == role, HttpStatus.FORBIDDEN, "Seu perfil não permite esta ação.");
    }
}
