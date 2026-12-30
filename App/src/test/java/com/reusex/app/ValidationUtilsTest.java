package com.reusex.app;

import com.reusex.app.utils.ValidationUtils;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ValidationUtilsTest {

    @Test
    public void validatesIndianMobileNumbers() {
        assertTrue(ValidationUtils.isValidIndianMobile("9876543210"));
        assertTrue(ValidationUtils.isValidIndianMobile("+91 9876543210"));
        assertFalse(ValidationUtils.isValidIndianMobile("12345"));
        assertFalse(ValidationUtils.isValidIndianMobile("1234567890")); // must start 6-9
        assertEquals("9876543210", ValidationUtils.normalizeIndianMobile("+91 9876543210"));
    }

    @Test
    public void validatesPricesAndPasswords() {
        assertTrue(ValidationUtils.isValidPassword("StrongPass123"));
        assertFalse(ValidationUtils.isValidPassword("short"));
        assertTrue(ValidationUtils.isValidPrice("499"));
        assertFalse(ValidationUtils.isValidPrice("0"));
        assertFalse(ValidationUtils.isValidPrice("-100"));
    }
}
