package com.nvs.ams.domain.models.enums;

import java.text.Normalizer;
import java.util.Locale;

/** Urgência declarada na triagem: a rapidez exigida pelo negócio (cruza com a severidade na matriz). */
public enum UrgencyLevel {
    HIGH("Alta"),
    MEDIUM("Média"),
    LOW("Baixa");

    private final String label;

    UrgencyLevel(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Aceita HIGH/MEDIUM/LOW ou alta/média/baixa (com ou sem acento). Devolve null se não reconhecer. */
    public static UrgencyLevel parse(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String token = Normalizer.normalize(value.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toUpperCase(Locale.ROOT);
        return switch (token) {
            case "HIGH", "ALTA" -> HIGH;
            case "MEDIUM", "MEDIA" -> MEDIUM;
            case "LOW", "BAIXA" -> LOW;
            default -> null;
        };
    }
}
