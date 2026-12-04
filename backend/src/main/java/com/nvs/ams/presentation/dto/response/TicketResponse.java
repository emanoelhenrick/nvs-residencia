package com.nvs.ams.presentation.dto.response;

import java.util.List;

/**
 * Chamado no formato do ITicket do frontend. Datas são strings ISO-8601 em UTC,
 * sempre truncadas em segundos (o frontend compara algumas datas como texto).
 */
public record TicketResponse(
        String id,
        String kind,
        String title,
        String description,
        String category,
        String errorCode,
        String impact,
        boolean affectsOthers,
        String scope,
        String status,
        String severity,
        String priority,
        String urgency,
        String urgencyLevel,
        Requester requester,
        String unitId,
        String device,
        String assignee,
        String assigneeId,
        Supplier supplier,
        String openedAt,
        List<Evidence> evidences,
        List<Comment> comments,
        List<History> history,
        Sla sla,
        String parentId,
        List<String> childIds,
        GroupDecision group,
        Action groupDismissed,
        Action resolution,
        Action cancellation,
        Action reopening,
        String closedAuto,
        List<Action> reassessments,
        List<Action> escalations
) {
    public record Requester(String id, String name) {}

    public record Supplier(String org, String contact, String userId) {}

    public record Evidence(String id, String name, int sizeKb, String by, String at,
                           String note, String kind) {}

    public record Comment(String id, String author, String at, String text) {}

    public record History(String id, String at, String author, String from, String to,
                          String text, String kind) {}

    public record Action(String text, String by, String at) {}

    public record GroupDecision(String text, String by, String at, String criterion,
                                String evidenceNote) {}

    public record FirstResponse(String by, String at, String text) {}

    public record Sla(
            long consumedMin,
            String runningSince,
            String pausedSince,
            String pauseReason,
            FirstResponse firstResponse,
            String concludedAt,
            String attentionAt,
            String violatedAt
    ) {}
}
