package com.example.myapplication.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import com.example.myapplication.domain.VehicleListing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

internal const val MAX_VEHICLE_PHOTOS = 5

internal class VehicleListingStore(context: Context) {
    private val app = context.applicationContext
    private val root = File(app.filesDir, "vehicle-listings")
    private val pending = File(root, "drafts")

    fun photoFile(draft: String, filename: String): File = File(File(pending, draft), filename)

    suspend fun importPhoto(draft: String, uri: Uri): String = withContext(Dispatchers.IO) {
        val name = UUID.randomUUID().toString() + ".jpg"
        val target = photoFile(draft, name)
        check(target.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
        val source = ImageDecoder.createSource(app.contentResolver, uri)
        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val size = info.size
            val ratio = minOf(1.0, 1600.0 / maxOf(size.width, size.height))
            decoder.setTargetSize(
                (size.width * ratio).toInt().coerceAtLeast(1),
                (size.height * ratio).toInt().coerceAtLeast(1)
            )
        }
        var saved = false
        try {
            target.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it)) }
            saved = true
            name
        } finally {
            bitmap.recycle()
            if (!saved) target.delete()
        }
    }

    suspend fun submit(account: String, draft: String, listing: VehicleListing, photos: List<String>) =
        withContext(Dispatchers.IO) {
            require(listing.valid())
            require(photos.size in 1..MAX_VEHICLE_PHOTOS && photos.distinct() == photos)
            val owner = File(File(root, "approved"), account)
            val destination = File(owner, draft)
            if (destination.isDirectory) return@withContext
            check(owner.isDirectory || owner.mkdirs())
            val source = File(pending, draft)
            check(photos.all { photoFile(draft, it).length() > 0L })
            val data = JSONObject().apply {
                put("address", listing.address)
                put("year", listing.year.toInt())
                put("brand", listing.brand)
                put("model", listing.model)
                put("transmission", listing.transmission)
                put("mileage", listing.mileage.toInt())
                put("description", listing.description)
                put("photos", JSONArray(photos))
                put("status", "approved")
            }
            File(source, "listing.json").writeText(data.toString())
            check(source.renameTo(destination) || destination.isDirectory)
        }
}
