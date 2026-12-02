package com.nvs.ams.services.support;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

public final class Dates {

    private Dates() {
    }

    /**
     * ISO-8601 em UTC truncado em segundos (ex.: 2026-12-01T19:17:05Z). O formato
     * tem sempre o mesmo tamanho, então a comparação como texto no frontend é segura.
     */
    public static String iso(Instant instant) {
        return instant == null ? null : instant.truncatedTo(ChronoUnit.SECONDS).toString();
    }

    /** Hora local (HH:mm) usada nos textos de pausa/retomada do histórico. */
    public static String clock(Instant instant, ZoneId zone) {
        return DateTimeFormatter.ofPattern("HH:mm").withZone(zone).format(instant);
    }
}
