package com.example.myapplication

import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myapplication.ui.listing.VehicleListingFragment
import com.example.myapplication.ui.main.MainActivity
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myapplication.data.MAX_VEHICLE_PHOTOS
import com.example.myapplication.data.VehicleListingStore
import com.example.myapplication.domain.VehicleListing
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class VehicleListingTest {
    private val listing = VehicleListing("Тестовый адрес", "2020", "Volkswagen", "Polo", "Механическая", "75000", "Тест")

    @Test fun validatesRequiredFieldsAndNumbers() {
        assertTrue(listing.valid(2026))
        assertFalse(listing.copy(address = " ").valid(2026))
        assertFalse(listing.copy(year = "2027").valid(2026))
        assertFalse(listing.copy(year = "text").valid(2026))
        assertFalse(listing.copy(brand = "").valid(2026))
        assertFalse(listing.copy(model = "").valid(2026))
        assertFalse(listing.copy(transmission = "").valid(2026))
        assertFalse(listing.copy(mileage = "-1").valid(2026))
        assertFalse(listing.copy(description = "").valid(2026))
    }

    @Test fun savesFivePhotosAndDoesNotDuplicateSubmission() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = VehicleListingStore(context)
        val draft = UUID.randomUUID().toString()
        val account = UUID.randomUUID().toString()
        val input = File.createTempFile("listing-test-", ".png", context.cacheDir)
        val drafts = File(context.filesDir, "vehicle-listings/drafts/$draft")
        val owner = File(context.filesDir, "vehicle-listings/approved/$account")
        try {
            val bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
            input.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            bitmap.recycle()
            assertTrue(runCatching { store.submit(account, draft, listing, emptyList()) }.isFailure)
            val photos = List(MAX_VEHICLE_PHOTOS) { store.importPhoto(draft, Uri.fromFile(input)) }
            assertEquals(MAX_VEHICLE_PHOTOS, photos.distinct().size)
            assertTrue(runCatching { store.submit(account, draft, listing, photos + photos.first()) }.isFailure)
            store.submit(account, draft, listing, photos)
            store.submit(account, draft, listing, photos)
            assertFalse(drafts.exists())
            val saved = File(owner, draft)
            val data = JSONObject(File(saved, "listing.json").readText())
            assertEquals("approved", data.getString("status"))
            assertEquals(75000, data.getInt("mileage"))
            assertEquals(MAX_VEHICLE_PHOTOS, data.getJSONArray("photos").length())
            assertTrue(photos.all { File(saved, it).length() > 0 })
            assertEquals(1, owner.listFiles()?.size)
        } finally {
            input.delete()
            drafts.deleteRecursively()
            owner.deleteRecursively()
        }
    }

    @Test fun wizardPreservesFieldsAndGatesNavigation() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.openScreen(VehicleListingFragment())
                it.supportFragmentManager.executePendingTransactions()
                it.findViewById<View>(R.id.rentalFooter).controls<Button>().single().performClick()

                val root = it.findViewById<View>(R.id.rentalBody)
                val footer = it.findViewById<View>(R.id.rentalFooter)
                assertFalse(footer.controls<Button>().single().isEnabled)
                root.controls<EditText>().single().setText("   ")
                assertFalse(footer.controls<Button>().single().isEnabled)
                root.controls<EditText>().single().setText("Тестовый адрес")
                assertTrue(footer.controls<Button>().single().performClick())
                val inputs = root.controls<EditText>()
                listOf("2020", "Volkswagen", "Polo", "75000", "Тест").forEachIndexed { index, value ->
                    inputs[index].setText(value)
                }
                assertFalse(footer.controls<Button>().single().isEnabled)
                root.controls<Spinner>().single().setSelection(1)
            }
            scenario.recreate()
            scenario.onActivity {
                val root = it.findViewById<View>(R.id.rentalBody)
                val footer = it.findViewById<View>(R.id.rentalFooter)
                assertEquals("Volkswagen", root.controls<EditText>()[1].text.toString())
                assertEquals(1, root.controls<Spinner>().single().selectedItemPosition)
                val send = footer.controls<Button>().single()
                assertTrue(send.isEnabled)
                send.performClick()
                assertFalse(footer.controls<Button>().single().isEnabled)
                assertEquals(2, root.controls<Button>().size)
                it.onBackPressedDispatcher.onBackPressed()
                assertEquals("Polo", root.controls<EditText>()[2].text.toString())
                it.onBackPressedDispatcher.onBackPressed()
                assertEquals("Тестовый адрес", root.controls<EditText>().single().text.toString())
                it.onBackPressedDispatcher.onBackPressed()
                it.onBackPressedDispatcher.onBackPressed()
                it.supportFragmentManager.executePendingTransactions()
                assertTrue(it.findViewById<View>(R.id.connectRow).isShown)
            }
        }
    }

    private fun View.descendants(): Sequence<View> = sequence {
        yield(this@descendants)
        if (this@descendants is ViewGroup) {
            for (index in 0 until childCount) yieldAll(getChildAt(index).descendants())
        }
    }

    private inline fun <reified T : View> View.controls(): List<T> = descendants().filterIsInstance<T>().toList()
}
