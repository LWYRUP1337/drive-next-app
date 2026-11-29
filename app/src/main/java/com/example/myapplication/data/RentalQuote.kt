package com.example.myapplication.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

internal data class RentalQuote(val start: LocalDate, val end: LocalDate, val dailyPrice: Int) {
    val days = ChronoUnit.DAYS.between(start, end)
    val rent = days * dailyPrice
    val insurance = days * 300L
    val total = rent + insurance
    val deposit = 5_000L

    init {
        require(days > 0 && dailyPrice >= 0)
    }
}
