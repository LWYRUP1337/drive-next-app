package com.example.myapplication.ui.listing

import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.view.ContextThemeWrapper
import androidx.core.content.FileProvider
import androidx.core.widget.doAfterTextChanged
import com.example.myapplication.R
import com.example.myapplication.data.MAX_VEHICLE_PHOTOS
import com.example.myapplication.data.VehicleListingStore
import com.example.myapplication.data.currentDriver
import com.example.myapplication.domain.VehicleListing
import com.example.myapplication.ui.common.showError
import com.example.myapplication.ui.rental.RentalScreen
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class VehicleListingFragment : RentalScreen() {
    private enum class Step { INTRO, ADDRESS, DETAILS, PHOTOS }

    private var step = Step.INTRO
    private var draft = UUID.randomUUID().toString()
    private var listing = VehicleListing("", "", "", "", "", "", "")
    private val photos = mutableListOf<String>()
    private var cameraName: String? = null
    private var busy = false
    private lateinit var repository: VehicleListingStore
    private lateinit var next: MaterialButton

    private val singlePhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        if (it != null) importPhotos(listOf(it))
    }
    private val gallery = (2..MAX_VEHICLE_PHOTOS).associateWith { limit ->
        registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(limit)) { importPhotos(it) }
    }
    private val camera = registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val file = cameraName?.let { File(cameraDirectory(), it) }
        cameraName = null
        if (file != null && success && file.length() > 0L &&
            view != null && step == Step.PHOTOS && photos.size < MAX_VEHICLE_PHOTOS) {
            importPhotos(listOf(cameraUri(file)), file)
        } else {
            file?.delete()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        repository = VehicleListingStore(requireContext())
        savedInstanceState?.let {
            step = Step.valueOf(it.getString("step", Step.INTRO.name))
            draft = it.getString("draft", draft)
            val fields = it.getStringArray("fields")
            if (fields != null) {
                listing = VehicleListing(fields[0], fields[1], fields[2], fields[3], fields[4], fields[5], fields[6])
            }
            photos.clear()
            photos.addAll(it.getStringArrayList("photos").orEmpty())
            cameraName = it.getString("camera")
        }
        val back = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = previous()
        }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, back)
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("step", step.name)
        outState.putString("draft", draft)
        outState.putStringArray("fields", with(listing) {
            arrayOf(address, year, brand, model, transmission, mileage, description)
        })
        outState.putStringArrayList("photos", ArrayList(photos))
        outState.putString("camera", cameraName)
        super.onSaveInstanceState(outState)
    }

    private fun previous() {
        if (busy) return
        when (step) {
            Step.INTRO -> host.showSettings()
            Step.ADDRESS -> advance(Step.INTRO)
            Step.DETAILS -> advance(Step.ADDRESS)
            Step.PHOTOS -> advance(Step.DETAILS)
        }
    }

    private fun advance(target: Step) {
        step = target
        render()
    }

    private fun render() {
        body.removeAllViews()
        footer.removeAllViews()
        header(getString(when (step) {
            Step.INTRO -> R.string.listing_intro
            Step.PHOTOS -> R.string.listing_photos
            else -> R.string.add_vehicle
        }))
        requireView().findViewById<View>(R.id.rentalBack).setOnClickListener { previous() }
        when (step) {
            Step.INTRO -> intro()
            Step.ADDRESS -> addressForm()
            Step.DETAILS -> detailsForm()
            Step.PHOTOS -> photoForm()
        }
    }

    private fun intro() {
        body.label(getString(R.string.listing_intro_text))
        information(R.string.listing_process, R.string.listing_process_text)
        information(R.string.listing_rules, R.string.listing_rules_text)
        information(R.string.listing_support, R.string.listing_support_text)
        footer.action(getString(R.string.listing_start)) { advance(Step.ADDRESS) }
    }

    private fun information(title: Int, description: Int) {
        val block = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(6), dp(14), dp(6))
            setBackgroundResource(R.color.header_bg)
        }
        body.addView(block, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        block.label(getString(title), heading = true)
        block.label(getString(description))
    }

    private fun addressForm() {
        next = footer.action(getString(R.string.listing_next)) { advance(Step.DETAILS) }
        field(R.string.listing_address, listing.address) { listing = listing.copy(address = it) }
        updateNext()
    }

    private fun detailsForm() {
        next = footer.action(getString(R.string.listing_send)) { advance(Step.PHOTOS) }
        field(R.string.listing_year, listing.year, InputType.TYPE_CLASS_NUMBER) { listing = listing.copy(year = it) }
        field(R.string.listing_brand, listing.brand) { listing = listing.copy(brand = it) }
        field(R.string.listing_model, listing.model) { listing = listing.copy(model = it) }
        transmissionField()
        field(R.string.listing_mileage, listing.mileage, InputType.TYPE_CLASS_NUMBER) { listing = listing.copy(mileage = it) }
        field(R.string.listing_description, listing.description, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE) {
            listing = listing.copy(description = it)
        }
        updateNext()
    }

    private fun field(label: Int, value: String, type: Int = InputType.TYPE_CLASS_TEXT, update: (String) -> Unit) {
        body.label(getString(label))
        val wrapper = TextInputLayout(ContextThemeWrapper(requireContext(), R.style.Field))
        val input = TextInputEditText(wrapper.context).apply {
            inputType = type
            setText(value)
        }
        wrapper.addView(input, LinearLayout.LayoutParams(-1, -2))
        body.addView(wrapper, LinearLayout.LayoutParams(-1, -2))
        input.doAfterTextChanged {
            update(it.toString().trim())
            updateNext()
        }
    }

    private fun transmissionField() {
        body.label(getString(R.string.listing_transmission))
        val options = resources.getStringArray(R.array.listing_transmissions)
        val spinner = Spinner(requireContext(), Spinner.MODE_DROPDOWN)
        spinner.contentDescription = getString(R.string.listing_transmission)
        spinner.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, options).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinner.setSelection(options.indexOf(listing.transmission).coerceAtLeast(0))
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                listing = listing.copy(transmission = if (position == 0) "" else options[position])
                updateNext()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
                listing = listing.copy(transmission = "")
                updateNext()
            }
        }
        body.addView(spinner, LinearLayout.LayoutParams(-1, dp(48)))
    }

    private fun updateNext() {
        next.isEnabled = when (step) {
            Step.ADDRESS -> listing.address.isNotBlank()
            Step.DETAILS -> listing.valid()
            Step.PHOTOS -> photos.isNotEmpty() && !busy
            Step.INTRO -> true
        }
    }

    private fun photoForm() {
        body.label(getString(R.string.listing_photo_count, photos.size, MAX_VEHICLE_PHOTOS))
        photos.firstOrNull()?.let { body.addView(preview(it, 0), LinearLayout.LayoutParams(-1, dp(180))) }
        for (offset in 1 until photos.size step 2) {
            val row = LinearLayout(requireContext())
            for (index in offset until minOf(offset + 2, photos.size)) {
                row.addView(preview(photos[index], index), LinearLayout.LayoutParams(0, dp(112), 1f).apply {
                    if (index > offset) marginStart = dp(8)
                })
            }
            if (offset + 1 == photos.size) row.addView(View(requireContext()), LinearLayout.LayoutParams(0, dp(112), 1f))
            body.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        }
        body.action(getString(R.string.listing_gallery), outlined = true) { pickGallery() }.isEnabled =
            photos.size < MAX_VEHICLE_PHOTOS && !busy
        body.action(getString(R.string.listing_camera), outlined = true) { openCamera() }.isEnabled =
            photos.size < MAX_VEHICLE_PHOTOS && !busy
        next = footer.action(getString(R.string.listing_next)) { button -> submit(button) }
        updateNext()
    }

    private fun preview(name: String, index: Int): ImageView = ImageView(requireContext()).apply {
        contentDescription = getString(R.string.listing_photo, index + 1)
        scaleType = ImageView.ScaleType.CENTER_CROP
        val file = repository.photoFile(draft, name)
        val options = BitmapFactory.Options().apply { inSampleSize = 3 }
        setImageBitmap(BitmapFactory.decodeFile(file.path, options))
    }

    private fun pickGallery() {
        if (busy) return
        val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        when (val remaining = MAX_VEHICLE_PHOTOS - photos.size) {
            0 -> Unit
            1 -> singlePhoto.launch(request)
            else -> gallery.getValue(remaining).launch(request)
        }
    }

    private fun cameraDirectory() = File(requireContext().cacheDir, "images")
    private fun cameraUri(file: File): Uri =
        FileProvider.getUriForFile(requireContext(), "${requireContext().packageName}.fileprovider", file)

    private fun openCamera() {
        if (busy || cameraName != null || photos.size >= MAX_VEHICLE_PHOTOS) return
        runCatching {
            val directory = cameraDirectory()
            check(directory.isDirectory || directory.mkdirs())
            val file = File.createTempFile("vehicle-", ".jpg", directory)
            cameraName = file.name
            camera.launch(cameraUri(file))
        }.onFailure {
            cameraName?.let { File(cameraDirectory(), it).delete() }
            cameraName = null
            requireContext().showError(getString(R.string.listing_camera_error))
        }
    }

    private fun importPhotos(uris: List<Uri>, cameraFile: File? = null) {
        if (uris.isEmpty() || view == null || step != Step.PHOTOS || busy) return
        change(next, getString(R.string.listing_photo_error)) {
            busy = true
            render()
            var failed = false
            try {
                for (uri in uris.distinct().take(MAX_VEHICLE_PHOTOS - photos.size)) {
                    try {
                        photos.add(repository.importPhoto(draft, uri))
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        failed = true
                    }
                }
            } finally {
                withContext(NonCancellable + Dispatchers.IO) { cameraFile?.delete() }
                busy = false
            }
            render()
            if (failed) requireContext().showError(getString(R.string.listing_photo_error))
            if (!failed && cameraFile != null && photos.size < MAX_VEHICLE_PHOTOS) {
                MaterialAlertDialogBuilder(requireContext())
                    .setMessage(R.string.listing_more_photos)
                    .setNegativeButton(R.string.listing_photo_done, null)
                    .setPositiveButton(R.string.listing_camera) { _, _ -> openCamera() }
                    .show()
            }
        }
    }

    private fun submit(button: MaterialButton) {
        if (busy || photos.isEmpty()) return
        change(button, getString(R.string.listing_submit_error)) {
            busy = true
            try {
                repository.submit(currentDriver().account, draft, listing, photos.toList())
                host.showVehicleListingSuccess()
            } finally {
                busy = false
            }
        }
    }
}
