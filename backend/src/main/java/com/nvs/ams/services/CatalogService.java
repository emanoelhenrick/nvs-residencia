package com.nvs.ams.services;

import java.util.Comparator;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nvs.ams.domain.models.Category;
import com.nvs.ams.domain.models.Team;
import com.nvs.ams.domain.models.User;
import com.nvs.ams.infra.repositories.CategoryRepository;
import com.nvs.ams.infra.repositories.TeamRepository;
import com.nvs.ams.infra.repositories.UserRepository;
import com.nvs.ams.presentation.exception.ApiException;

import lombok.RequiredArgsConstructor;

/** Sessão atual e cadastros de apoio (categorias e equipes). */
@Service
@RequiredArgsConstructor
public class CatalogService {

    private final UserRepository users;
    private final CategoryRepository categories;
    private final TeamRepository teams;

    /** Dados da sessão: mesmos campos do IUser do frontend, mais a equipe do atendente. */
    public record MeResponse(String id, String name, String email, String role, String unitId,
                             String city, String supplier, String device, boolean active,
                             TeamItem team) {}

    public record CategoryItem(Long id, String name) {}

    public record TeamItem(Long id, String name, String level) {}

    @Transactional(readOnly = true)
    public MeResponse me(Long userId) {
        User u = users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Usuário não encontrado."));
        return new MeResponse(u.getCode(), u.getName(), u.getEmail(), u.getRole().name(),
                u.getUnit() == null ? null : u.getUnit().getId(),
                u.getUnit() == null ? null : u.getUnit().getCity(),
                u.getSupplier(), u.getDevice(), u.isActive(),
                u.getTeam() == null ? null : team(u.getTeam()));
    }

    @Transactional(readOnly = true)
    public List<CategoryItem> categories() {
        return categories.findAll().stream()
                .sorted(Comparator.comparing(Category::getName))
                .map(c -> new CategoryItem(c.getId(), c.getName()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TeamItem> teams() {
        return teams.findAll().stream()
                .sorted(Comparator.comparing(Team::getName))
                .map(CatalogService::team)
                .toList();
    }

    private static TeamItem team(Team t) {
        return new TeamItem(t.getId(), t.getName(), t.getLevel().name());
    }
}
