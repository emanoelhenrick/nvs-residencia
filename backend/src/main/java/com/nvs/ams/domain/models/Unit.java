package com.nvs.ams.domain.models;

import com.nvs.ams.domain.models.enums.LocationType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "unit")
@Getter
@Setter
@NoArgsConstructor
public class Unit {

    @Id
    @Column(nullable = false, length = 30)
    private String id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private LocationType type;

    @Column(nullable = false, length = 100)
    private String city;

    @Column(nullable = false, length = 2)
    private String uf;

    // Nome do gerente da unidade (texto livre no cadastro).
    @Column(nullable = false)
    private String manager;
}
