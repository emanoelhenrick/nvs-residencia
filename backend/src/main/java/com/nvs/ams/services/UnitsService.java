package com.nvs.ams.services;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nvs.ams.domain.models.Unit;
import com.nvs.ams.domain.models.User;
import com.nvs.ams.domain.models.enums.LocationType;
import com.nvs.ams.domain.models.enums.UserRole;
import com.nvs.ams.infra.repositories.DeviceRepository;
import com.nvs.ams.infra.repositories.TicketRepository;
import com.nvs.ams.infra.repositories.UnitRepository;
import com.nvs.ams.infra.repositories.UserRepository;
import com.nvs.ams.presentation.dto.request.UnitRequest;
import com.nvs.ams.presentation.dto.response.UnitResponse;
import com.nvs.ams.presentation.exception.ApiException;

import lombok.RequiredArgsConstructor;

import static com.nvs.ams.services.support.Rules.allow;
import static com.nvs.ams.services.support.Rules.need;
import static com.nvs.ams.services.support.Rules.text;

@Service
@RequiredArgsConstructor
public class UnitsService {

    private final UnitRepository units;
    private final UserRepository users;
    private final TicketRepository tickets;
    private final DeviceRepository devices;

    @Transactional
    public UnitResponse create(Long userId, UnitRequest req) {
        requireLeader(userId);
        String id = text(req.id());
        need(!id.isEmpty() && !text(req.city()).isEmpty() && text(req.uf()).length() == 2
                && !text(req.manager()).isEmpty(), "Preencha todos os campos da unidade.");
        LocationType type = parseType(req.type());
        need(id.length() <= 30, "O identificador da unidade deve ter no máximo 30 caracteres.");
        need(!units.existsByIdIgnoreCase(id), HttpStatus.CONFLICT,
                "A unidade " + id + " já está cadastrada.");

        Unit unit = new Unit();
        unit.setId(id);
        apply(unit, type, req);
        units.save(unit);
        return UnitResponse.from(unit);
    }

    @Transactional(readOnly = true)
    public List<UnitResponse> list() {
        return units.findAllByOrderByIdAsc().stream().map(UnitResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public UnitResponse get(String unitId) {
        return UnitResponse.from(findUnit(unitId));
    }

    @Transactional
    public UnitResponse update(Long userId, String unitId, UnitRequest req) {
        requireLeader(userId);
        Unit unit = findUnit(unitId);
        need(!text(req.city()).isEmpty() && text(req.uf()).length() == 2
                && !text(req.manager()).isEmpty(), "Preencha todos os campos da unidade.");
        apply(unit, parseType(req.type()), req);
        return UnitResponse.from(unit);
    }

    @Transactional
    public UnitResponse delete(Long userId, String unitId) {
        requireLeader(userId);
        Unit unit = findUnit(unitId);
        need(!users.existsByUnitId(unit.getId()) && !tickets.existsByUnitId(unit.getId())
                        && !devices.existsByUnitId(unit.getId()), HttpStatus.CONFLICT,
                "Não é possível excluir a unidade " + unit.getId()
                        + ": há usuários, dispositivos ou chamados vinculados.");
        UnitResponse deleted = UnitResponse.from(unit);
        units.delete(unit);
        return deleted;
    }

    private void apply(Unit unit, LocationType type, UnitRequest req) {
        unit.setType(type);
        unit.setCity(text(req.city()));
        unit.setUf(text(req.uf()).toUpperCase());
        unit.setManager(text(req.manager()));
    }

    private LocationType parseType(String type) {
        return switch (text(type)) {
            case UnitResponse.STORE_LABEL, "STORE" -> LocationType.STORE;
            case UnitResponse.DC_LABEL, "DISTRIBUTION_CENTER" -> LocationType.DISTRIBUTION_CENTER;
            default -> throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Tipo de unidade inválido.");
        };
    }

    private Unit findUnit(String unitId) {
        return units.findById(text(unitId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Unidade não encontrada."));
    }

    private void requireLeader(Long userId) {
        User user = users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Usuário não encontrado."));
        allow(user, UserRole.LEADER);
    }
}
