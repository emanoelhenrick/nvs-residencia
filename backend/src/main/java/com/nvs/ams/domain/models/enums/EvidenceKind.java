package com.nvs.ams.domain.models.enums;

import java.util.Locale;

public enum EvidenceKind {
    INICIAL, COMPLEMENTAR, LAUDO, RELATO;

    public String token() {
        return name().toLowerCase(Locale.ROOT);
    }
}
