package com.nvs.ams.services;

import java.time.Clock;
import java.util.List;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nvs.ams.domain.models.Unit;
import com.nvs.ams.domain.models.User;
import com.nvs.ams.domain.models.enums.UserRole;
import com.nvs.ams.infra.repositories.NotificationRepository;
import com.nvs.ams.infra.repositories.TicketCommentRepository;
import com.nvs.ams.infra.repositories.TicketRepository;
import com.nvs.ams.infra.repositories.UnitRepository;
import com.nvs.ams.infra.repositories.UserRepository;
import com.nvs.ams.presentation.dto.request.CreateUserRequest;
import com.nvs.ams.presentation.dto.request.UpdateUserAccessRequest;
import com.nvs.ams.presentation.dto.response.UserResponse;
import com.nvs.ams.presentation.exception.ApiException;
import com.nvs.ams.services.support.Roles;

import static com.nvs.ams.services.support.Rules.allow;
import static com.nvs.ams.services.support.Rules.need;
import static com.nvs.ams.services.support.Rules.requireText;
import static com.nvs.ams.services.support.Rules.text;

/** Administração de usuários (listagem para atribuição, cadastro e alteração de acesso). */
@Service
public class UserAdminService {

    static final Pattern EMAIL = Pattern.compile("^\\S+@\\S+\\.\\S+$");

    private final UserRepository users;
    private final UnitRepository units;
    private final TicketRepository tickets;
    private final TicketCommentRepository comments;
    private final NotificationRepository notifications;
    private final AccessLogService accessLog;
    private final PasswordEncoder passwordEncoder;
    private final String provisionalPassword;

    public UserAdminService(UserRepository users, UnitRepository units, TicketRepository tickets,
                            TicketCommentRepository comments, NotificationRepository notifications,
                            AccessLogService accessLog, PasswordEncoder passwordEncoder,
                            @Value("${nvs.auth.provisional-password:demo@nexo123}") String provisionalPassword) {
        this.users = users;
        this.units = units;
        this.tickets = tickets;
        this.comments = comments;
        this.notifications = notifications;
        this.accessLog = accessLog;
        this.passwordEncoder = passwordEncoder;
        this.provisionalPassword = provisionalPassword;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> list(Long userId, String role, Boolean active, Boolean assignable) {
        User user = findUser(userId);
        allow(user, Roles.STAFF);
        UserRole roleFilter = role == null || role.isBlank() ? null : parseRole(role);
        return users.findAll().stream()
                .filter(u -> roleFilter == null || u.getRole() == roleFilter)
                .filter(u -> active == null || u.isActive() == active)
                .filter(u -> !Boolean.TRUE.equals(assignable)
                        || (u.isActive() && Roles.ASSIGNABLE.contains(u.getRole())))
                .map(UserResponse::from)
                .toList();
    }

    @Transactional
    public UserResponse create(Long userId, CreateUserRequest body) {
        User admin = findUser(userId);
        allow(admin, UserRole.LEADER);
        String name = text(body.name());
        String email = text(body.email()).toLowerCase();
        need(name.length() >= 3 && EMAIL.matcher(email).matches(), "Informe nome e e-mail válidos.");
        UserRole role = parseRole(body.role());
        need(!users.existsByEmailIgnoreCase(email), HttpStatus.CONFLICT,
                "Já existe um usuário com este e-mail.");

        Unit unit = null;
        if (role == UserRole.REQUESTER) {
            unit = units.findById(text(body.unitId()))
                    .orElseThrow(() -> new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                            "Selecione a unidade do usuário."));
        }
        String supplier = text(body.supplier());
        if (role == UserRole.SUPPLIER) {
            need(!supplier.isEmpty(), "Informe o fornecedor.");
        }

        User created = new User();
        created.setCode((role == UserRole.SUPPLIER ? "EXT-" : "USR-")
                + String.format("%05d", users.nextCodeNumber()));
        created.setName(name);
        created.setEmail(email);
        created.setPassword(passwordEncoder.encode(provisionalPassword));
        created.setRole(role);
        created.setUnit(unit);
        created.setSupplier(role == UserRole.SUPPLIER ? supplier : null);
        created.setActive(true);
        users.save(created);

        accessLog.record(com.nvs.ams.services.TicketAudit.authorOf(admin),
                "Usuário " + name + " cadastrado",
                "Perfil " + role.name() + ". Senha provisória definida pelo administrador.");
        return UserResponse.from(created);
    }

    @Transactional
    public UserResponse updateAccess(Long userId, String code, UpdateUserAccessRequest body) {
        User admin = findUser(userId);
        allow(admin, UserRole.LEADER);
        User target = users.findByCode(text(code))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Usuário não encontrado."));
        UserRole role = parseRole(body.role());
        String why = requireText(body.justification(), "Justificativa", 10);
        boolean active = Boolean.TRUE.equals(body.active());
        need(!(target.getId().equals(admin.getId()) && (!active || role != UserRole.LEADER)),
                HttpStatus.CONFLICT, "Você não pode inativar ou rebaixar o seu próprio acesso.");
        if (role == UserRole.REQUESTER) {
            need(target.getUnit() != null,
                    "Este usuário não possui unidade vinculada para o perfil Loja/CD.");
        }
        if (role == UserRole.SUPPLIER) {
            need(target.getSupplier() != null && !target.getSupplier().isBlank(),
                    "Este usuário não possui fornecedor vinculado para o perfil Fornecedor.");
        }

        String before = target.getRole().name() + "/" + (target.isActive() ? "ativo" : "inativo");
        target.setRole(role);
        target.setActive(active);
        accessLog.record(com.nvs.ams.services.TicketAudit.authorOf(admin),
                "Acesso de " + target.getName() + " atualizado",
                before + " → " + role.name() + "/" + (active ? "ativo" : "inativo")
                        + ". Justificativa: " + why);
        return UserResponse.from(target);
    }

    @Transactional
    public UserResponse delete(Long userId, String code) {
        User admin = findUser(userId);
        allow(admin, UserRole.LEADER);
        User target = users.findByCode(text(code))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Usuário não encontrado."));
        need(!target.getId().equals(admin.getId()), HttpStatus.CONFLICT,
                "Você não pode excluir o seu próprio acesso.");
        need(!tickets.existsByRequesterId(target.getId()) && !tickets.existsByAssigneeId(target.getId())
                        && !tickets.existsBySupplierUserId(target.getId())
                        && !comments.existsByAuthorUserId(target.getId()),
                HttpStatus.CONFLICT,
                "Não é possível excluir: o usuário possui chamados ou comentários. Inative o acesso.");
        UserResponse deleted = UserResponse.from(target);
        notifications.deleteByUserId(target.getId());
        users.delete(target);
        return deleted;
    }

    private UserRole parseRole(String role) {
        try {
            return UserRole.valueOf(text(role));
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Perfil inválido.");
        }
    }

    private User findUser(Long userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Usuário não encontrado."));
    }
}
