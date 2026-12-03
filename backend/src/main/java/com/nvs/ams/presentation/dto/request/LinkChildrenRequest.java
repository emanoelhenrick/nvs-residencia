package com.nvs.ams.presentation.dto.request;

import java.util.List;

/** POST /tickets/{id}/children: protocolos a vincular e a justificativa da confirmação. */
public record LinkChildrenRequest(List<String> childIds, String justification) {
}
