package com.etiqa.emoney.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CardServiceTest {

    @Test
    void luhnAcceptsValidAndRejectsInvalid() {
        assertTrue(CardService.luhn("4111111111111111"));
        assertFalse(CardService.luhn("4111111111111112"));
    }

    @Test
    void validateRejectsBadInput() {
        CardService s = new CardService();
        assertNotNull(s.validate("Amru", "4111111111111112", "12/35", "123")); // bad number
        assertNotNull(s.validate("Amru", "5555555555554444", "01/20", "123")); // expired
        assertNotNull(s.validate("Amru", "5555555555554444", "12/35", "12"));  // bad CVV
        assertNull(s.validate("Amru", "5555 5555 5555 4444", "12/35", "123")); // ok
    }

    @Test
    void firstCardIsDefaultAndRemovePromotesNext() {
        CardService s = new CardService();               // has 1 demo default card
        long demoId = s.findDefault().orElseThrow().getId();
        long newId = s.add("Amru", "5555555555554444", "12/35").getId();
        assertEquals(demoId, s.findDefault().orElseThrow().getId());
        assertTrue(s.setDefault(newId));
        assertTrue(s.remove(newId));
        assertEquals(demoId, s.findDefault().orElseThrow().getId());
    }
}
