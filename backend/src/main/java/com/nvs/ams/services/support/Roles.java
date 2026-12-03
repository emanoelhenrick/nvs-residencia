package com.nvs.ams.services.support;

import java.util.Set;

import com.nvs.ams.domain.models.enums.UserRole;

public final class Roles {

    /** Perfis internos que atendem chamados (N1, especialista e líder). */
    public static final Set<UserRole> STAFF =
            Set.of(UserRole.TRIAGE_AGENT, UserRole.SPECIALIST, UserRole.LEADER);

    /** Perfis que podem receber a atribuição de um chamado. */
    public static final Set<UserRole> ASSIGNABLE =
            Set.of(UserRole.TRIAGE_AGENT, UserRole.SPECIALIST, UserRole.SUPPLIER);

    private Roles() {
    }

    public static boolean isStaff(UserRole role) {
        return STAFF.contains(role);
    }
}
