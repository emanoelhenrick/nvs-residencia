package com.nvs.ams.infra.repositories;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.security.core.userdetails.UserDetails;

import com.nvs.ams.domain.models.User;
import com.nvs.ams.domain.models.enums.UserRole;

public interface UserRepository extends JpaRepository<User, Long> {

    UserDetails findUserDetailsByEmail(String email);

    Optional<User> findUserByEmail(String email);

    Optional<User> findByEmailIgnoreCase(String email);

    Optional<User> findByCode(String code);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByUnitId(String unitId);

    List<User> findByRoleInAndActiveTrue(Collection<UserRole> roles);

    // Número da sequence que gera o código público do usuário (USR-/EXT-).
    @Query(value = "SELECT nextval('user_code_seq')", nativeQuery = true)
    long nextCodeNumber();
}
