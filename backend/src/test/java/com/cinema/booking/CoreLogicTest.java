package com.cinema.booking;

import com.cinema.booking.common.Pricing;
import com.cinema.booking.service.QrService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class CoreLogicTest {

    @Test
    void seatPricingUsesMultipliers() {
        BigDecimal base = new BigDecimal("10.00");
        assertEquals(new BigDecimal("10.00"), Pricing.price(base, "STANDARD"));
        assertEquals(new BigDecimal("14.00"), Pricing.price(base, "PREMIUM"));
        assertEquals(new BigDecimal("18.00"), Pricing.price(base, "VIP"));
    }

    @Test
    void loyaltyRules() {
        assertEquals(2, Pricing.pointsFor(new BigDecimal("27.50")));
        assertEquals(0, Pricing.pointsFor(new BigDecimal("9.99")));
        assertEquals(5, Pricing.maxRedeemable(new BigDecimal("27.50")));
    }

    @Test
    void qrCodeIsAValidPng() {
        byte[] png = Base64.getDecoder().decode(new QrService().pngBase64("CINEMA-AI|TEST", 200));
        assertTrue(png.length > 100);
        assertEquals((byte) 0x89, png[0]);
        assertEquals((byte) 'P', png[1]);
        assertEquals((byte) 'N', png[2]);
        assertEquals((byte) 'G', png[3]);
    }
}
