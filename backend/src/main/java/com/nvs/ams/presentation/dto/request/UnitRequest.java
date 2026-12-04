package com.nvs.ams.presentation.dto.request;

/** Cadastro/edição de unidade. Na edição o "id" do corpo é ignorado (vale o da URL). */
public record UnitRequest(String id, String type, String city, String uf, String manager) {
}
