package com.nvs.ams.presentation.dto.request;

/** Arquivo anexado: o frontend envia apenas nome e tamanho (KB). */
public record FileRequest(String name, Integer sizeKb) {
}
