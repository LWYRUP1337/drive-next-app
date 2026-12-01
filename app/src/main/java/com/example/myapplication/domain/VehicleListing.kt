package com.example.myapplication.domain

import java.time.Year

internal data class VehicleListing(
    val address: String,
    val year: String,
    val brand: String,
    val model: String,
    val transmission: String,
    val mileage: String,
    val description: String
) {
    fun valid(currentYear: Int = Year.now().value): Boolean =
        address.isNotBlank() &&
            year.toIntOrNull()?.let { it in 1886..currentYear } == true &&
            brand.isNotBlank() && model.isNotBlank() && transmission.isNotBlank() &&
            mileage.toIntOrNull()?.let { it >= 0 } == true && description.isNotBlank()
}
