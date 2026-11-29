package com.example.myapplication.ui.rental

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.view.ContextThemeWrapper
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.myapplication.R
import com.example.myapplication.data.RentalStore
import com.example.myapplication.data.currentDriver
import com.example.myapplication.domain.Car
import com.example.myapplication.ui.common.showError
import com.example.myapplication.ui.main.MainActivity
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun Fragment.openCar(car: Car, action: Int) {
    val screen = if (action == R.string.details) CarDetailsFragment() else CheckoutFragment()
    screen.arguments = bundleOf("car_id" to car.id)
    (requireActivity() as MainActivity).openScreen(screen)
}

abstract class RentalScreen : Fragment(R.layout.fragment_rental) {
    protected val host get() = requireActivity() as MainActivity
    internal val store get() = RentalStore.get(requireContext())
    protected val body get() = requireView().findViewById<LinearLayout>(R.id.rentalBody)
    protected val footer get() = requireView().findViewById<LinearLayout>(R.id.rentalFooter)
    protected val heart get() = requireView().findViewById<ImageButton>(R.id.rentalHeart)

    protected fun header(title: String, back: Boolean = true) {
        requireView().findViewById<TextView>(R.id.rentalTitle).text = title
        requireView().findViewById<View>(R.id.rentalBack).apply {
            visibility = if (back) View.VISIBLE else View.INVISIBLE
            setOnClickListener { parentFragmentManager.popBackStack() }
        }
    }

    protected fun load(block: suspend () -> Unit) {
        body.removeAllViews()
        footer.removeAllViews()
        val spinner = requireView().findViewById<View>(R.id.rentalProgress)
        spinner.visibility = View.VISIBLE
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                body.removeAllViews()
                footer.removeAllViews()
                body.label(getString(R.string.error_load_cars))
                body.action("Повторить") { load(block) }
            } finally {
                spinner.visibility = View.GONE
            }
        }
    }

    protected fun change(button: View, error: String, block: suspend () -> Unit) {
        button.isEnabled = false
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                requireContext().showError(error)
            } finally {
                button.isEnabled = true
            }
        }
    }

    protected fun LinearLayout.label(value: String, heading: Boolean = false): TextView {
        return TextView(ContextThemeWrapper(context, if (heading) R.style.Text_Title else R.style.Text)).apply {
            text = value
            setPadding(0, dp(7), 0, dp(7))
            addView(this, LinearLayout.LayoutParams(-1, -2))
        }
    }

    protected fun LinearLayout.row(label: String, value: String) {
        val row = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        val left = TextView(ContextThemeWrapper(context, R.style.Text)).apply { text = label }
        row.addView(left, LinearLayout.LayoutParams(0, -2, 1f))
        val right = TextView(ContextThemeWrapper(context, R.style.Text)).apply {
            text = value
            gravity = Gravity.END
        }
        row.addView(right, LinearLayout.LayoutParams(0, -2, 1f))
        row.setPadding(0, dp(8), 0, dp(8))
        addView(row, LinearLayout.LayoutParams(-1, -2))
    }

    protected fun LinearLayout.action(
        caption: String,
        outlined: Boolean = false,
        click: (MaterialButton) -> Unit
    ): MaterialButton {
        return MaterialButton(ContextThemeWrapper(context, if (outlined) R.style.Button_Outlined else R.style.Button)).apply {
            text = caption
            minHeight = dp(48)
            cornerRadius = dp(12)
            if (outlined) {
                backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.white))
                strokeColor = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.stroke))
                strokeWidth = dp(1)
                setTextColor(ContextCompat.getColor(context, R.color.text_outlined_button))
            }
            setOnClickListener { click(this) }
            addView(this, LinearLayout.LayoutParams(-1, -2))
        }
    }

    protected fun LinearLayout.carCard(car: Car, large: Boolean = false) {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            if (!large) setBackgroundResource(R.drawable.bg_car_card)
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        val image = ImageView(context).apply {
            setImageResource(R.drawable.car_mercedes)
            scaleType = ImageView.ScaleType.FIT_CENTER
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        card.addView(image, LinearLayout.LayoutParams(-1, dp(if (large) 216 else 104)))
        card.label(car.brand + " " + car.model, heading = true)
        card.label("${money(car.pricePerDay.toLong())} в день")
        addView(card, LinearLayout.LayoutParams(-1, -2))
    }

    protected fun dp(value: Int): Int = (value * resources.displayMetrics.density + .5f).toInt()

    protected fun money(value: Long): String = NumberFormat.getIntegerInstance(Locale.forLanguageTag("ru-RU")).format(value) + " ₽"

    protected fun date(value: LocalDate): String = value.format(DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.forLanguageTag("ru-RU")))

    protected fun address(car: Car) = car.address.ifBlank { "Адрес выдачи уточняется" }

    internal suspend fun account() = currentDriver().account
}
