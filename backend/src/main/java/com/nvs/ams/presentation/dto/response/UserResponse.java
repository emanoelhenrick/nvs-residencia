package com.nvs.ams.presentation.dto.response;

import com.nvs.ams.domain.models.User;

/** Mesmo formato do IUser do frontend (e das claims do JWT). */
public record UserResponse(
        String id,
        String name,
        String email,
        String role,
        String unitId,
        String city,
        String supplier,
        String device,
        boolean active
) {
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getCode(), user.getName(), user.getEmail(), user.getRole().name(),
                user.getUnit() == null ? null : user.getUnit().getId(),
                user.getUnit() == null ? null : user.getUnit().getCity(),
                user.getSupplier(), user.getDevice(), user.isActive());
    }
}
