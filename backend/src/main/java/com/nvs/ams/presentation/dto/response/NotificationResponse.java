package com.nvs.ams.presentation.dto.response;

import com.nvs.ams.domain.models.Notification;
import com.nvs.ams.services.support.Dates;

public record NotificationResponse(
        String id,
        String userId,
        String title,
        String text,
        String ticketId,
        String at,
        boolean read
) {
    public static NotificationResponse from(Notification n) {
        return new NotificationResponse(
                String.valueOf(n.getId()), n.getUser().getCode(), n.getTitle(), n.getText(),
                n.getTicketProtocol(), Dates.iso(n.getCreatedAt()), n.isRead());
    }
}
