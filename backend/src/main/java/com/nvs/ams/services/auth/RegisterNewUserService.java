
package com.nvs.ams.services.auth;

import com.nvs.ams.domain.models.User;
import com.nvs.ams.domain.models.Unit;
import com.nvs.ams.domain.models.Team;
import com.nvs.ams.domain.models.enums.UserRole;
import com.nvs.ams.infra.repositories.UnitRepository;
import com.nvs.ams.infra.repositories.TeamRepository;
import com.nvs.ams.infra.repositories.UserRepository;
import com.nvs.ams.presentation.exception.ApiException;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RegisterNewUserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UnitRepository unitRepository;
    private final TeamRepository teamRepository;

    @Transactional
    public User registerRequester(
            String name, String email, String password, String unitId) {

        Unit unit = unitRepository.findById(unitId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "Unidade não encontrada"));

        return register(
                name, email, password, UserRole.REQUESTER, unit, null, null);
    }

    @Transactional
    public User registerStaff(
            String name, String email, String password,
            UserRole role, Long teamId) {

        if (role == UserRole.SUPPLIER) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Informe o nome do fornecedor para cadastrar este perfil.");
        }

        return registerStaff(name, email, password, role, null, teamId);
    }

    @Transactional
    public User registerStaff(
            String name, String email, String password,
            UserRole role, String supplier, Long teamId) {

        if (role == null || role == UserRole.REQUESTER) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "REQUESTER deve ser cadastrado pelo endpoint público.");
        }

        Team team = null;

        if (requiresTeam(role)) {
            if (teamId == null) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "O perfil informado exige uma equipe.");
            }

            team = teamRepository.findById(teamId)
                    .orElseThrow(() -> new ApiException(
                            HttpStatus.NOT_FOUND, "Equipe não encontrada."));
        } else if (teamId != null) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "O perfil informado não deve possuir equipe.");
        }

        if (role == UserRole.SUPPLIER
                && (supplier == null || supplier.isBlank())) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Informe o nome do fornecedor.");
        }

        return register(
                name, email, password, role, null, team, supplier);
    }

    private User register(
            String name,
            String email,
            String password,
            UserRole role,
            Unit unit,
            Team team,
            String supplier) {

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "E-mail já registrado.");
        }

        User newUser = new User();

        String prefix = role == UserRole.SUPPLIER ? "EXT-" : "USR-";

        newUser.setCode(prefix + String.format(
                "%05d", userRepository.nextCodeNumber()));

        newUser.setName(name);
        newUser.setEmail(email.toLowerCase());
        newUser.setPassword(passwordEncoder.encode(password));
        newUser.setRole(role);
        newUser.setUnit(unit);
        newUser.setTeam(team);
        newUser.setSupplier(
                role == UserRole.SUPPLIER ? supplier : null);

        // Solicitantes aguardam ativação; funcionários são criados ativos.
        newUser.setActive(role != UserRole.REQUESTER);

        return userRepository.save(newUser);
    }

    private boolean requiresTeam(UserRole role) {
        return role == UserRole.TRIAGE_AGENT
                || role == UserRole.SPECIALIST;
    }
}
