package com.finora.common.currency;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "currencies")
public class Currency {

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "code", length = 3, nullable = false, columnDefinition = "CHAR(3)")
    private String code;

    @Column(name = "name", length = 64, nullable = false)
    private String name;

    @Column(name = "symbol", length = 8, nullable = false)
    private String symbol;

    @Column(name = "minor_unit_digits", nullable = false)
    private short minorUnitDigits;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    public String getCode() { return code; }
    public String getName() { return name; }
    public String getSymbol() { return symbol; }
    public short getMinorUnitDigits() { return minorUnitDigits; }
    public boolean isActive() { return active; }
}
