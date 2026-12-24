package com.finora.common.currency;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "exchange_rates")
public class ExchangeRate {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "from_currency", length = 3, nullable = false, columnDefinition = "CHAR(3)")
    private String fromCurrency;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "to_currency", length = 3, nullable = false, columnDefinition = "CHAR(3)")
    private String toCurrency;

    @Column(name = "rate", precision = 19, scale = 8, nullable = false)
    private BigDecimal rate;

    @Column(name = "rate_date", nullable = false)
    private LocalDate rateDate;

    @Column(name = "source", length = 32, nullable = false)
    private String source = "SYSTEM";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getFromCurrency() { return fromCurrency == null ? null : fromCurrency.trim(); }
    public void setFromCurrency(String fromCurrency) { this.fromCurrency = fromCurrency; }
    public String getToCurrency() { return toCurrency == null ? null : toCurrency.trim(); }
    public void setToCurrency(String toCurrency) { this.toCurrency = toCurrency; }
    public BigDecimal getRate() { return rate; }
    public void setRate(BigDecimal rate) { this.rate = rate; }
    public LocalDate getRateDate() { return rateDate; }
    public void setRateDate(LocalDate rateDate) { this.rateDate = rateDate; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
}
