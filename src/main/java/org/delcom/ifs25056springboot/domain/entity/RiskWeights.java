package org.delcom.ifs25056springboot.domain.entity;

import java.math.BigDecimal;

public final class RiskWeights {
    public static final BigDecimal MIN = new BigDecimal("0.1");
    public static final BigDecimal MAX = new BigDecimal("5.0");
    private static final BigDecimal DEFAULT_HOURS = new BigDecimal("1.0");
    private static final BigDecimal DEFAULT_CAPITAL = new BigDecimal("1.5");
    private static final BigDecimal DEFAULT_IP = new BigDecimal("2.0");

    private final BigDecimal hours;
    private final BigDecimal capital;
    private final BigDecimal ip;

    public RiskWeights() {
        this(DEFAULT_HOURS, DEFAULT_CAPITAL, DEFAULT_IP);
    }

    public RiskWeights(BigDecimal hours, BigDecimal capital, BigDecimal ip) {
        this.hours = validate(hours);
        this.capital = validate(capital);
        this.ip = validate(ip);
    }

    public BigDecimal getHours() {
        return hours;
    }

    public BigDecimal getCapital() {
        return capital;
    }

    public BigDecimal getIp() {
        return ip;
    }

    private static BigDecimal validate(BigDecimal value) {
        if (value == null || value.compareTo(MIN) < 0 || value.compareTo(MAX) > 0) {
            throw new IllegalArgumentException("Bobot risiko harus antara 0.1 dan 5.0");
        }
        return value;
    }
}
