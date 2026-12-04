package com.nvs.ams.services;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nvs.ams.config.JwtUtil;
import com.nvs.ams.domain.models.Unit;
import com.nvs.ams.domain.models.User;
import com.nvs.ams.domain.models.enums.UserRole;
import com.nvs.ams.infra.repositories.UnitRepository;
import com.nvs.ams.infra.repositories.UserRepository;
import com.nvs.ams.presentation.dto.request.LoginRequest;
import com.nvs.ams.presentation.dto.request.RegisterRequest;
import com.nvs.ams.presentation.dto.response.AuthResponse;
import com.nvs.ams.presentation.dto.response.MessageResponse;
import com.nvs.ams.presentation.exception.ApiException;

import lombok.RequiredArgsConstructor;

import static com.nvs.ams.services.support.Rules.need;
import static com.nvs.ams.services.support.Rules.text;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository users;
    private final UnitRepository units;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String email = text(request.email());
        String password = request.password() == null ? "" : request.password();
        User user = users.findByEmailIgnoreCase(email)
                .filter(candidate -> passwordEncoder.matches(password, candidate.getPassword()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "E-mail ou senha inválidos."));
        need(user.isActive(), HttpStatus.FORBIDDEN, "Seu acesso ainda não foi ativado pelo administrador.");
        return new AuthResponse(jwtUtil.generateToken(user.getEmail(), claimsOf(user)));
    }

    /** Autocadastro de Loja/CD: nasce inativo e depende da ativação pelo administrador. */
    @Transactional
    public MessageResponse register(RegisterRequest request) {
        String name = text(request.name());
        String email = text(request.email()).toLowerCase();
        String password = request.password() == null ? "" : request.password();
        need(name.length() >= 3, "Informe seu nome completo.");
        need(UserAdminService.EMAIL.matcher(email).matches(), "Informe um e-mail válido.");
        need(password.length() >= 6, "A senha deve ter ao menos 6 caracteres.");
        need(password.length() <= 72, "A senha deve ter no máximo 72 caracteres.");
        Unit unit = units.findById(text(request.unitId()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "Selecione uma unidade válida."));
        need(!users.existsByEmailIgnoreCase(email), HttpStatus.CONFLICT,
                "Já existe um cadastro com este e-mail.");

        User user = new User();
        user.setCode("USR-" + String.format("%05d", users.nextCodeNumber()));
        user.setName(name);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(password));
        user.setRole(UserRole.REQUESTER);
        user.setUnit(unit);
        user.setActive(false);
        users.save(user);
        return new MessageResponse("Cadastro registrado. Aguarde a ativação pelo administrador.");
    }

    /** Claims = IUser do frontend (id, name, email, role, unitId, city, supplier, device, active). */
    private Map<String, Object> claimsOf(User user) {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("id", user.getCode());
        claims.put("name", user.getName());
        claims.put("email", user.getEmail());
        claims.put("role", user.getRole().name());
        claims.put("unitId", user.getUnit() == null ? null : user.getUnit().getId());
        claims.put("city", user.getUnit() == null ? null : user.getUnit().getCity());
        claims.put("supplier", user.getSupplier());
        claims.put("device", user.getDevice());
        claims.put("active", user.isActive());
        return claims;
    }
}
