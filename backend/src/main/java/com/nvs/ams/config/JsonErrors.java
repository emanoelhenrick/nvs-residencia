package com.nvs.ams.config;

import java.io.IOException;

import jakarta.servlet.http.HttpServletResponse;

/** Escreve erros no mesmo formato do restante da API: { "status": n, "message": "..." }. */
final class JsonErrors {

    private JsonErrors() {
    }

    static void write(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"status\":" + status + ",\"message\":\"" + message + "\"}");
    }
}
