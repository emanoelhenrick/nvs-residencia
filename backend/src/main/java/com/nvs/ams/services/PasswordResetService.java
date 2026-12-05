package com.nvs.ams.services;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nvs.ams.domain.models.PasswordResetToken;
import com.nvs.ams.domain.models.User;
import com.nvs.ams.infra.repositories.PasswordResetTokenRepository;
import com.nvs.ams.infra.repositories.UserRepository;

import static com.nvs.ams.services.support.Rules.need;
import static com.nvs.ams.services.support.Rules.text;

/**
 * Redefinição de senha por token de uso único (30 min). Só o hash SHA-256 do token é gravado.
 * Ainda não há envio de e-mail: o link é escrito no log da aplicação (uso em desenvolvimento).
 * Para produção, troque {@link #deliver} por um envio real (SMTP, SES etc.).
 */
@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    private static final Duration TTL = Duration.ofMinutes(30);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final PasswordResetTokenRepository tokens;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final String resetUrl;

    public PasswordResetService(UserRepository users, PasswordResetTokenRepository tokens,
                                PasswordEncoder passwordEncoder, Clock clock,
                                @Value("${nvs.auth.reset-url:http://localhost:4200/reset-password}") String resetUrl) {
        this.users = users;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.resetUrl = resetUrl;
    }

    /** Sempre termina sem erro, exista ou não o e-mail (não revela cadastros). */
    @Transactional
    public void requestReset(String email) {
        String normalized = text(email).toLowerCase();
        if (normalized.isEmpty()) {
            return;
        }
        users.findByEmailIgnoreCase(normalized).filter(User::isActive).ifPresent(user -> {
            Instant now = clock.instant();
            // Invalida pedidos anteriores ainda não usados.
            tokens.findByUserIdAndUsedAtIsNull(user.getId()).forEach(t -> t.setUsedAt(now));
            byte[] raw = new byte[32];
            RANDOM.nextBytes(raw);
            String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
            tokens.save(new PasswordResetToken(user, sha256(token), now, now.plus(TTL)));
            deliver(user, resetUrl + "?token=" + token);
        });
    }

    @Transactional
    public void reset(String token, String newPassword) {
        String raw = text(token);
        need(!raw.isEmpty(), "Link de redefinição inválido.");
        String password = newPassword == null ? "" : newPassword;
        need(password.length() >= 6, "A senha deve ter ao menos 6 caracteres.");
        need(password.length() <= 72, "A senha deve ter no máximo 72 caracteres.");

        PasswordResetToken stored = tokens.findByTokenHash(sha256(raw)).orElse(null);
        Instant now = clock.instant();
        need(stored != null && stored.getUsedAt() == null && now.isBefore(stored.getExpiresAt()),
                "Link de redefinição inválido ou expirado. Solicite um novo.");
        User user = stored.getUser();
        need(user.isActive(), "Seu acesso ainda não foi ativado pelo administrador.");
        user.setPassword(passwordEncoder.encode(password));
        stored.setUsedAt(now);
    }

    /** Entrega do link. Em desenvolvimento, apenas registra no log. */
    protected void deliver(User user, String link) {
        log.info("Redefinição de senha solicitada para {}. Link (válido por {} min): {}",
                user.getEmail(), TTL.toMinutes(), link);
    }

    static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }
}
