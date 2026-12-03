package com.nvs.ams.presentation.dto.response;

import com.nvs.ams.domain.models.AccessLog;
import com.nvs.ams.services.support.Dates;

public record AccessLogResponse(String id, String at, String by, String title, String text) {

    public static AccessLogResponse from(AccessLog log) {
        return new AccessLogResponse(String.valueOf(log.getId()), Dates.iso(log.getCreatedAt()),
                log.getByName(), log.getTitle(), log.getText());
    }
}
