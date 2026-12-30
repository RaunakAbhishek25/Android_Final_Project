package com.reusex.app;

import com.reusex.app.utils.Constants;
import com.reusex.app.utils.CurrencyUtils;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CurrencyUtilsTest {

    @Test
    public void formatsInrWithoutForeignCurrency() {
        String formatted = CurrencyUtils.formatInr(1299);
        assertTrue(formatted.startsWith("₹"));
        assertFalse(formatted.contains("$"));
        assertFalse(formatted.contains("USD"));
        assertFalse(formatted.contains("EUR"));
        assertEquals("₹1,299", formatted);
    }

    @Test
    public void formatsLargeIndianGrouping() {
        assertEquals("₹25,000", CurrencyUtils.formatInr(25000));
        assertEquals("₹1,50,000", CurrencyUtils.formatInr(150000));
    }

    @Test
    public void formatsDonationLabels() {
        assertEquals("FREE", CurrencyUtils.formatDonationLabel(false));
        assertEquals("FREE (₹0)", CurrencyUtils.formatDonationLabel(true));
    }

    @Test
    public void checksInrPriceBrackets() {
        assertTrue(CurrencyUtils.matchesPriceBracket(199, Constants.PRICE_UNDER_500));
        assertFalse(CurrencyUtils.matchesPriceBracket(500, Constants.PRICE_UNDER_500));
        assertTrue(CurrencyUtils.matchesPriceBracket(750, Constants.PRICE_500_1000));
        assertTrue(CurrencyUtils.matchesPriceBracket(2500, Constants.PRICE_1000_5000));
        assertTrue(CurrencyUtils.matchesPriceBracket(8500, Constants.PRICE_5000_10000));
        assertTrue(CurrencyUtils.matchesPriceBracket(15000, Constants.PRICE_ABOVE_10000));
    }
}
