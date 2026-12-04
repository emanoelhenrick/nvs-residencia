package com.nvs.ams.domain.models.enums;

import java.util.Locale;

public enum HistoryKind {
    OPEN, TRIAGE, ASSIGN, PAUSE, RESUME, RESOLVE, CANCEL, REOPEN, CLOSE, SLA,
    ESCALATION, LINK, REASSESSMENT, CONTINUE;

    public String token() {
        return name().toLowerCase(Locale.ROOT);
    }
}
