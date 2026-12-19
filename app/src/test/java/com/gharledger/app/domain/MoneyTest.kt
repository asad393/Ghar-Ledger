package com.gharledger.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {
    @Test fun parsesWholeRupees() = assertEquals(500_000L, Money.parseToPaisa("5000"))
    @Test fun parsesGroupedAmounts() = assertEquals(1_445_000L, Money.parseToPaisa("14,450"))
    @Test fun parsesDecimals() = assertEquals(125_050L, Money.parseToPaisa("1250.50"))
    @Test fun parsesOneDecimal() = assertEquals(125_050L, Money.parseToPaisa("1250.5"))
    @Test fun parsesCurrencyPrefixes() {
        assertEquals(65_000L, Money.parseToPaisa("Rs. 650"))
        assertEquals(65_000L, Money.parseToPaisa("PKR 650"))
        assertEquals(65_000L, Money.parseToPaisa("Rs 650.00"))
    }
    @Test fun rejectsBadInput() {
        assertNull(Money.parseToPaisa(""))
        assertNull(Money.parseToPaisa("abc"))
        assertNull(Money.parseToPaisa("-50"))
        assertNull(Money.parseToPaisa("1.234"))
        assertNull(Money.parseToPaisa("1.2.3"))
        assertNull(Money.parseToPaisa("99999999999999"))
    }
    @Test fun noFloatingPointDrift() {
        // 0.1 + 0.2 style errors cannot happen with integer paisa
        val a = Money.parseToPaisa("0.10")!!
        val b = Money.parseToPaisa("0.20")!!
        assertEquals(30L, a + b)
        assertEquals("PKR 0.30", Money.format(a + b))
    }
    @Test fun formats() {
        assertEquals("PKR 14,450", Money.format(1_445_000L))
        assertEquals("PKR 1,250.50", Money.format(125_050L))
        assertEquals("PKR 0", Money.format(0L))
        assertEquals("PKR 1,000,000", Money.format(100_000_000L))
        assertEquals("-PKR 500", Money.format(-50_000L))
        assertEquals("999", Money.format(99_900L, withPrefix = false))
    }
    @Test fun inputRoundTrip() {
        assertEquals("1250", Money.toInput(125_000L))
        assertEquals("1250.5", Money.toInput(125_050L))
        assertEquals("1250.05", Money.toInput(125_005L))
        assertEquals(125_005L, Money.parseToPaisa(Money.toInput(125_005L)))
    }
    @Test fun decimalForCsv() = assertEquals("1250.50", Money.toDecimal(125_050L))
}
