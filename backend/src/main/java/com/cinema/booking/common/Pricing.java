package com.cinema.booking.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Seat pricing and loyalty-point rules. */
public final class Pricing {
    private Pricing() {}

    public static BigDecimal multiplier(String seatType) {
        return switch (seatType) {
            case "VIP" -> new BigDecimal("1.80");
            case "PREMIUM" -> new BigDecimal("1.40");
            default -> BigDecimal.ONE;
        };
    }

    public static BigDecimal price(BigDecimal base, String seatType) {
        return base.multiply(multiplier(seatType)).setScale(2, RoundingMode.HALF_UP);
    }

    /** 1 loyalty point for every full 10 currency units paid. */
    public static int pointsFor(BigDecimal amountPaid) {
        return amountPaid.divideToIntegralValue(BigDecimal.TEN).intValue();
    }

    /** At most 20% of the subtotal may be paid with points (1 point = 1 currency unit). */
    public static int maxRedeemable(BigDecimal subtotal) {
        return subtotal.multiply(new BigDecimal("0.20")).setScale(0, RoundingMode.DOWN).intValue();
    }
}
