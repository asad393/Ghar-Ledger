package com.gharledger.app.receipt

import com.gharledger.app.TestData.day
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodpandaParserTest {
    private val sample = listOf(
        "foodpanda",
        "Order #x1y2-abc",
        "Your order from Kababjees - Peshawar",
        "Delivered on 14 Dec 2026, 8:41 PM",
        "1x Chicken Tikka Rs. 650.00",
        "2x Garlic Naan Rs. 240.00",
        "1x Raita",
        "Rs. 120.00",
        "Subtotal Rs. 1,010.00",
        "Delivery fee Rs. 99.00",
        "Voucher -Rs. 150.00",
        "Platform fee Rs. 10.00",
        "Total (incl. tax) Rs. 969.00",
    )

    @Test fun detectsFoodpanda() {
        assertTrue(FoodpandaReceiptParser.canParse(sample))
        assertFalse(FoodpandaReceiptParser.canParse(listOf("Some grocery store", "Total Rs. 100")))
        assertEquals("foodpanda", ReceiptParsers.pick(sample).id)
    }

    @Test fun extractsAllFields() {
        val r = FoodpandaReceiptParser.parse(sample)
        assertEquals("Kababjees - Peshawar", r.merchant)
        assertEquals(day(2026, 12, 14), r.dateEpochDay)
        assertEquals(3, r.items.size)
        assertEquals(ReceiptItem("Chicken Tikka", 1, 65_000L), r.items[0])
        assertEquals(ReceiptItem("Garlic Naan", 2, 24_000L), r.items[1])
        assertEquals(ReceiptItem("Raita", 1, 12_000L), r.items[2])
        assertEquals(101_000L, r.subtotalPaisa)
        assertEquals(9_900L, r.deliveryPaisa)
        assertEquals(15_000L, r.discountPaisa)
        assertEquals(1_000L, r.otherChargesPaisa)
        assertEquals(96_900L, r.totalPaisa)
    }

    @Test fun fallsBackToLargestAmountWhenNoTotalLine() {
        val r = FoodpandaReceiptParser.parse(listOf("foodpanda", "1x Burger Rs. 500", "Rs. 650"))
        assertEquals(65_000L, r.totalPaisa)
    }

    @Test fun parsesNumericDates() {
        assertEquals(day(2026, 12, 15), FoodpandaReceiptParser.findDate(listOf("Placed 15/12/2026 at 7 pm")))
        assertEquals(day(2026, 12, 15), FoodpandaReceiptParser.findDate(listOf("Dec 15, 2026")))
        assertEquals(day(2026, 12, 15), FoodpandaReceiptParser.findDate(listOf("2026-12-15")))
    }

    @Test fun emptyInputIsSafe() {
        val r = FoodpandaReceiptParser.parse(emptyList())
        assertEquals(0, r.items.size)
        assertEquals(null, r.totalPaisa)
    }

    @Test fun rowAssemblerJoinsColumns() {
        val rows = RowAssembler.assemble(
            listOf(
                OcrLine("Rs. 650", 400, 102, 480, 128),
                OcrLine("1x Zinger Burger", 20, 100, 200, 130),
                OcrLine("Total", 20, 200, 80, 230),
                OcrLine("Rs. 650", 400, 201, 480, 229),
            )
        )
        assertEquals(listOf("1x Zinger Burger  Rs. 650", "Total  Rs. 650"), rows)
        val r = FoodpandaReceiptParser.parse(listOf("foodpanda") + rows)
        assertEquals(1, r.items.size)
        assertEquals(65_000L, r.totalPaisa)
    }
}
