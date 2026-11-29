package com.example.myapplication.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.myapplication.domain.Car
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime

internal data class Driver(val account: String, val name: String, val license: String)

internal suspend fun currentDriver(): Driver {
    val auth = SupabaseProvider.client.auth
    auth.awaitInitialization()
    val user = checkNotNull(auth.currentUserOrNull())
    fun field(key: String) = user.userMetadata?.get(key)?.jsonPrimitive?.contentOrNull.orEmpty()
    val name = listOf(field("last_name"), field("first_name"), field("middle_name"))
        .filter(String::isNotBlank).joinToString(" ")
    return Driver(user.id, name, field("license_number"))
}

internal data class Booking(
    val id: Long,
    val car: Car,
    val quote: RentalQuote,
    val driver: String,
    val license: String,
    val cancelled: Boolean
) {
    val active: Boolean get() = !cancelled && LocalDateTime.now() < quote.end.atTime(8, 0)
}

internal class RentalStore(context: Context, databaseName: String = "drive_next_rentals.db") :
    SQLiteOpenHelper(context, databaseName, null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE favorites (
                account TEXT NOT NULL, car_id INTEGER NOT NULL, car TEXT NOT NULL,
                PRIMARY KEY (account, car_id)
            )
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE bookings (
                id INTEGER PRIMARY KEY AUTOINCREMENT, account TEXT NOT NULL,
                request TEXT NOT NULL, car_id INTEGER NOT NULL, car TEXT NOT NULL,
                starts TEXT NOT NULL, ends TEXT NOT NULL, driver TEXT NOT NULL,
                license TEXT NOT NULL, cancelled INTEGER NOT NULL DEFAULT 0,
                UNIQUE (account, request)
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX booking_dates ON bookings(account, car_id, starts, ends)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("Missing migration from $oldVersion to $newVersion")
    }

    suspend fun favorites(account: String): List<Car> = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery(
            "SELECT car FROM favorites WHERE account = ? ORDER BY rowid DESC", arrayOf(account)
        ).use { rows -> buildList { while (rows.moveToNext()) add(decodeCar(rows.getString(0))) } }
    }

    suspend fun setFavorite(account: String, car: Car, favorite: Boolean) = withContext(Dispatchers.IO) {
        if (favorite) {
            val values = ContentValues().apply {
                put("account", account)
                put("car_id", car.id)
                put("car", encodeCar(car))
            }
            check(writableDatabase.insertWithOnConflict("favorites", null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
        } else {
            writableDatabase.delete("favorites", "account = ? AND car_id = ?", arrayOf(account, car.id.toString()))
        }
        Unit
    }

    suspend fun reserve(driver: Driver, car: Car, quote: RentalQuote, request: String): Boolean =
        withContext(Dispatchers.IO) {
            val db = writableDatabase
            db.beginTransaction()
            try {
                val existing = db.rawQuery(
                    "SELECT 1 FROM bookings WHERE account = ? AND request = ?", arrayOf(driver.account, request)
                ).use { it.moveToFirst() }
                if (existing) return@withContext true
                require(quote.start >= LocalDate.now())
                val overlaps = db.rawQuery(
                    """SELECT 1 FROM bookings WHERE account = ? AND car_id = ? AND cancelled = 0
                       AND starts < ? AND ends > ? LIMIT 1""",
                    arrayOf(driver.account, car.id.toString(), quote.end.toString(), quote.start.toString())
                ).use { it.moveToFirst() }
                if (overlaps) return@withContext false
                db.insertOrThrow("bookings", null, ContentValues().apply {
                    put("account", driver.account)
                    put("request", request)
                    put("car_id", car.id)
                    put("car", encodeCar(car))
                    put("starts", quote.start.toString())
                    put("ends", quote.end.toString())
                    put("driver", driver.name)
                    put("license", driver.license)
                })
                db.setTransactionSuccessful()
                true
            } finally {
                db.endTransaction()
            }
        }

    suspend fun bookings(account: String): List<Booking> = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery(
            "SELECT id, car, starts, ends, driver, license, cancelled FROM bookings WHERE account = ? ORDER BY starts DESC, id DESC",
            arrayOf(account)
        ).use { rows ->
            buildList {
                while (rows.moveToNext()) {
                    val car = decodeCar(rows.getString(1))
                    val quote = RentalQuote(LocalDate.parse(rows.getString(2)), LocalDate.parse(rows.getString(3)), car.pricePerDay)
                    add(Booking(rows.getLong(0), car, quote, rows.getString(4), rows.getString(5), rows.getInt(6) != 0))
                }
            }
        }
    }

    suspend fun cancel(account: String, id: Long): Boolean = withContext(Dispatchers.IO) {
        val now = LocalDateTime.now()
        val firstActiveEnd = if (now.hour < 8) now.toLocalDate() else now.toLocalDate().plusDays(1)
        val values = ContentValues().apply { put("cancelled", 1) }
        writableDatabase.update("bookings", values,
            "account = ? AND id = ? AND cancelled = 0 AND ends >= ?",
            arrayOf(account, id.toString(), firstActiveEnd.toString())) == 1
    }

    private fun encodeCar(car: Car) = JSONObject().apply {
        put("id", car.id)
        put("brand", car.brand)
        put("model", car.model)
        put("price", car.pricePerDay)
        put("transmission", car.transmission)
        put("fuel", car.fuel)
        put("address", car.address)
        put("description", car.description)
    }.toString()

    private fun decodeCar(value: String): Car = JSONObject(value).run {
        Car(getLong("id"), getString("brand"), getString("model"), getInt("price"),
            getString("transmission"), getString("fuel"), optString("address"), optString("description"))
    }

    companion object {
        @Volatile private var instance: RentalStore? = null

        fun get(context: Context): RentalStore = instance ?: synchronized(this) {
            instance ?: RentalStore(context.applicationContext).also { instance = it }
        }
    }
}
