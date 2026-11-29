package com.example.myapplication

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myapplication.data.Driver
import com.example.myapplication.data.RentalQuote
import com.example.myapplication.data.RentalStore
import com.example.myapplication.domain.Car
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class RentalStoreTest {
    @Test fun favoritesAndBookingLifecycle() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = "rental-test-${UUID.randomUUID()}.db"
        val car = Car(1, "Volkswagen", "Polo", 1300, "М/Т", "Бензин")
        val driver = Driver("test-driver", "Тестовый водитель", "1234567890")
        val start = LocalDate.now().plusDays(1)
        val quote = RentalQuote(start, start.plusDays(2), car.pricePerDay)
        try {
            RentalStore(context, db).use { store ->
                assertTrue(store.favorites(driver.account).isEmpty())
                store.setFavorite(driver.account, car, true)
                store.setFavorite(driver.account, car, true)
                assertEquals(listOf(car), store.favorites(driver.account))
                assertTrue(store.favorites("other-account").isEmpty())
                assertTrue(store.reserve(driver, car, quote, "request-1"))
                assertTrue(store.reserve(driver, car, quote, "request-1"))
                assertFalse(store.reserve(driver, car, quote, "overlapping-request"))
                assertTrue(store.bookings("other-account").isEmpty())
            }
            RentalStore(context, db).use { store ->
                assertEquals(listOf(car), store.favorites(driver.account))
                store.setFavorite(driver.account, car, false)
                assertTrue(store.favorites(driver.account).isEmpty())
                val booking = store.bookings(driver.account).single()
                assertTrue(booking.active)
                assertEquals(quote, booking.quote)
                assertEquals(driver.license, booking.license)
                assertFalse(store.cancel("other-account", booking.id))
                assertTrue(store.cancel(driver.account, booking.id))
                assertFalse(store.cancel(driver.account, booking.id))
                assertTrue(store.bookings(driver.account).single().cancelled)
                assertTrue(store.reserve(driver, car, quote, "request-2"))
            }
        } finally {
            context.deleteDatabase(db)
        }
        Unit
    }
}
