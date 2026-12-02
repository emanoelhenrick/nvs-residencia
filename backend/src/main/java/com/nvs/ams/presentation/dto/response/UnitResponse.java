package com.nvs.ams.presentation.dto.response;

import com.nvs.ams.domain.models.Unit;
import com.nvs.ams.domain.models.enums.LocationType;

public record UnitResponse(String id, String type, String city, String uf, String manager) {

    public static final String STORE_LABEL = "Loja";
    public static final String DC_LABEL = "Centro de distribuição";

    public static UnitResponse from(Unit unit) {
        return new UnitResponse(unit.getId(), label(unit.getType()), unit.getCity(),
                unit.getUf(), unit.getManager());
    }

    public static String label(LocationType type) {
        return type == LocationType.DISTRIBUTION_CENTER ? DC_LABEL : STORE_LABEL;
    }
}
