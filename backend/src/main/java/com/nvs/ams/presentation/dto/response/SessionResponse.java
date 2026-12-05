
package com.nvs.ams.presentation.dto.response;

import com.nvs.ams.domain.models.User;

public record SessionResponse(
        Long id,
        String name,
        String email,
        String role,
        UnitResponse unit,
        TeamResponse team
) {
    public static SessionResponse from(User user) {
        return new SessionResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole().name(),
                user.getUnit() == null ? null : UnitResponse.from(user.getUnit()),
                user.getTeam() == null ? null : TeamResponse.from(user.getTeam())
        );
    }
}
