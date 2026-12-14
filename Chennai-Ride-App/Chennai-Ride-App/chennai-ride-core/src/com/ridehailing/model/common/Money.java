package com.ridehailing.model.common;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.Objects;

/**
 * Immutable value object representing an amount in Indian Rupees (INR).
 * Always scaled to 2 decimal places with HALF_UP rounding and never negative.
 */
public final class Money implements Comparable<Money> {
    public static final Money ZERO = new Money(BigDecimal.ZERO);

    private static final Locale INDIA_LOCALE = Locale.forLanguageTag("en-IN");
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final BigDecimal amount;

    private Money(BigDecimal rawAmount) {
        Objects.requireNonNull(rawAmount, "Money amount cannot be null");
        BigDecimal scaled = rawAmount.setScale(2, RoundingMode.HALF_UP);
        if (scaled.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Money cannot be negative: " + scaled);
        }
        this.amount = scaled;
    }

    public static Money of(long rupees) {
        return new Money(BigDecimal.valueOf(rupees));
    }

    public static Money of(String rupees) {
        Objects.requireNonNull(rupees, "Money string cannot be null");
        String trimmed = rupees.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Money string cannot be blank");
        }
        return new Money(new BigDecimal(trimmed));
    }

    public static Money of(BigDecimal rupees) {
        return new Money(rupees);
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public Money plus(Money other) {
        Objects.requireNonNull(other, "Cannot add null Money");
        return new Money(this.amount.add(other.amount));
    }

    public Money minus(Money other) {
        Objects.requireNonNull(other, "Cannot subtract null Money");
        return new Money(this.amount.subtract(other.amount));
    }

    public Money times(double factor) {
        if (Double.isNaN(factor) || Double.isInfinite(factor) || factor < 0) {
            throw new IllegalArgumentException("Multiplier must be a finite non-negative number: " + factor);
        }
        return times(BigDecimal.valueOf(factor));
    }

    public Money times(BigDecimal factor) {
        Objects.requireNonNull(factor, "Multiplier cannot be null");
        if (factor.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Multiplier cannot be negative: " + factor);
        }
        return new Money(this.amount.multiply(factor));
    }

    public Money percent(int pct) {
        if (pct < 0) {
            throw new IllegalArgumentException("Percentage cannot be negative: " + pct);
        }
        BigDecimal result = this.amount
                .multiply(BigDecimal.valueOf(pct))
                .divide(HUNDRED, 2, RoundingMode.HALF_UP);
        return new Money(result);
    }

    public boolean isGreaterThan(Money other) {
        Objects.requireNonNull(other, "Comparison Money cannot be null");
        return this.amount.compareTo(other.amount) > 0;
    }

    public boolean isGreaterThanOrEqual(Money other) {
        Objects.requireNonNull(other, "Comparison Money cannot be null");
        return this.amount.compareTo(other.amount) >= 0;
    }

    public boolean isLessThan(Money other) {
        Objects.requireNonNull(other, "Comparison Money cannot be null");
        return this.amount.compareTo(other.amount) < 0;
    }

    public boolean isLessThanOrEqual(Money other) {
        Objects.requireNonNull(other, "Comparison Money cannot be null");
        return this.amount.compareTo(other.amount) <= 0;
    }

    public Money max(Money other) {
        Objects.requireNonNull(other, "Comparison Money cannot be null");
        return this.amount.compareTo(other.amount) >= 0 ? this : other;
    }

    public Money min(Money other) {
        Objects.requireNonNull(other, "Comparison Money cannot be null");
        return this.amount.compareTo(other.amount) <= 0 ? this : other;
    }

    public boolean isZero() {
        return this.amount.compareTo(BigDecimal.ZERO) == 0;
    }

    @Override
    public int compareTo(Money other) {
        return this.amount.compareTo(other.amount);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Money other)) return false;
        return this.amount.compareTo(other.amount) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(amount.stripTrailingZeros());
    }

    @Override
    public String toString() {
        NumberFormat nf = NumberFormat.getNumberInstance(INDIA_LOCALE);
        nf.setMinimumFractionDigits(2);
        nf.setMaximumFractionDigits(2);
        return "\u20B9" + nf.format(amount);
    }
}
