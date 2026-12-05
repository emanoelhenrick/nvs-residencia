package com.nvs.ams.presentation.dto.request;

/** Comentário / envio de informação, com anexo opcional. */
public record CommentRequest(String text, FileRequest evidence) {
}
