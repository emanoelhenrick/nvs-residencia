package com.nvs.ams.presentation.dto.request;

/** Corpo simples { "text": "..." } usado por resume, resolve, cancel, reopen, reassess e escalate. */
public record TextRequest(String text) {
}
