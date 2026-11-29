package com.example.myapplication

import com.example.myapplication.data.RentalQuote
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class RentalQuoteTest {
    private val start = LocalDate.of(2026, 11, 29)

    @Test fun calculatesRentInsuranceAndRefundableDepositSeparately() {
        val quote = RentalQuote(start, start.plusDays(3), 2500)
        assertEquals(3L, quote.days)
        assertEquals(7500L, quote.rent)
        assertEquals(900L, quote.insurance)
        assertEquals(8400L, quote.total)
        assertEquals(5000L, quote.deposit)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsSameDayReturn() {
        RentalQuote(start, start, 2500)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsReturnBeforePickup() {
        RentalQuote(start, start.minusDays(1), 2500)
    }
}
